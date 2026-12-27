using System.Diagnostics;
using System.Runtime.InteropServices;
using Glidovo.Receiver.Core;

namespace Glidovo.Receiver.Platform.Windows;

/// <summary>
/// Safe native Win32 SendInput implementation of <see cref="IPlatformInputController"/>.
/// Tracks every held mouse button and keyboard key so <see cref="ReleaseAllInputs"/> guarantees
/// zero stuck inputs on disconnect, timeout, or app exit.
/// </summary>
public sealed class Win32SendInputController : IPlatformInputController
{
    private const uint INPUT_MOUSE = 0;
    private const uint INPUT_KEYBOARD = 1;

    private const uint MOUSEEVENTF_MOVE = 0x0001;
    private const uint MOUSEEVENTF_LEFTDOWN = 0x0002;
    private const uint MOUSEEVENTF_LEFTUP = 0x0004;
    private const uint MOUSEEVENTF_RIGHTDOWN = 0x0008;
    private const uint MOUSEEVENTF_RIGHTUP = 0x0010;
    private const uint MOUSEEVENTF_MIDDLEDOWN = 0x0020;
    private const uint MOUSEEVENTF_MIDDLEUP = 0x0040;
    private const uint MOUSEEVENTF_XDOWN = 0x0080;
    private const uint MOUSEEVENTF_XUP = 0x0100;
    private const uint MOUSEEVENTF_WHEEL = 0x0800;
    private const uint MOUSEEVENTF_HWHEEL = 0x1000;

    private const uint KEYEVENTF_EXTENDEDKEY = 0x0001;
    private const uint KEYEVENTF_KEYUP = 0x0002;
    private const uint KEYEVENTF_UNICODE = 0x0004;

    private readonly object _lock = new();
    private int _heldButtons;
    private readonly HashSet<ushort> _heldVks = [];

    public void MoveRelative(int dx, int dy, int wheelTicks, int panTicks)
    {
        if (dx != 0 || dy != 0) SendMouse(dx, dy, 0, MOUSEEVENTF_MOVE);
        if (wheelTicks != 0) SendMouse(0, 0, wheelTicks * 120, MOUSEEVENTF_WHEEL);
        if (panTicks != 0) SendMouse(0, 0, panTicks * 120, MOUSEEVENTF_HWHEEL);
    }

    public void SetMouseButtons(int buttonMask)
    {
        lock (_lock)
        {
            var diff = buttonMask ^ _heldButtons;
            if (diff == 0) return;
            if ((diff & 0x01) != 0) SendMouse(0, 0, 0, (buttonMask & 0x01) != 0 ? MOUSEEVENTF_LEFTDOWN : MOUSEEVENTF_LEFTUP);
            if ((diff & 0x02) != 0) SendMouse(0, 0, 0, (buttonMask & 0x02) != 0 ? MOUSEEVENTF_RIGHTDOWN : MOUSEEVENTF_RIGHTUP);
            if ((diff & 0x04) != 0) SendMouse(0, 0, 0, (buttonMask & 0x04) != 0 ? MOUSEEVENTF_MIDDLEDOWN : MOUSEEVENTF_MIDDLEUP);
            if ((diff & 0x08) != 0) SendMouse(0, 0, 1, (buttonMask & 0x08) != 0 ? MOUSEEVENTF_XDOWN : MOUSEEVENTF_XUP);
            if ((diff & 0x10) != 0) SendMouse(0, 0, 2, (buttonMask & 0x10) != 0 ? MOUSEEVENTF_XDOWN : MOUSEEVENTF_XUP);
            _heldButtons = buttonMask;
        }
    }

    public void ApplyHidKeyboardReport(ReadOnlySpan<byte> report8Bytes)
    {
        if (report8Bytes.Length < 8) return;
        var next = new HashSet<ushort>();
        foreach (var vk in HidToWindowsVkMapper.DecodeModifiers(report8Bytes[0]))
            next.Add(vk);

        for (var i = 2; i < 8; i++)
        {
            var usage = report8Bytes[i];
            if (usage != 0 && HidToWindowsVkMapper.TryMapHidKeyToVk(usage, out var vk))
                next.Add(vk);
        }

        lock (_lock)
        {
            // Release keys no longer held
            foreach (var vk in _heldVks.ToArray())
            {
                if (!next.Contains(vk))
                {
                    SendKey(vk, KEYEVENTF_KEYUP | (HidToWindowsVkMapper.IsExtendedKey(vk) ? KEYEVENTF_EXTENDEDKEY : 0));
                    _heldVks.Remove(vk);
                }
            }
            // Press newly held keys
            foreach (var vk in next)
            {
                if (_heldVks.Add(vk))
                {
                    SendKey(vk, HidToWindowsVkMapper.IsExtendedKey(vk) ? KEYEVENTF_EXTENDEDKEY : 0);
                }
            }
        }
    }

    public void SendUnicodeText(string text)
    {
        if (string.IsNullOrEmpty(text)) return;
        var inputs = new List<INPUT>(text.Length * 2);
        foreach (var ch in text)
        {
            if (ch == '\r') continue;
            if (ch == '\n')
            {
                inputs.Add(BuildKeyInput(0x0D, 0, 0));
                inputs.Add(BuildKeyInput(0x0D, 0, KEYEVENTF_KEYUP));
                continue;
            }
            inputs.Add(BuildKeyInput(0, ch, KEYEVENTF_UNICODE));
            inputs.Add(BuildKeyInput(0, ch, KEYEVENTF_UNICODE | KEYEVENTF_KEYUP));
        }
        if (inputs.Count > 0)
        {
            var arr = inputs.ToArray();
            SendInput((uint)arr.Length, arr, Marshal.SizeOf<INPUT>());
        }
    }

    public void SendConsumerUsage(ushort usage)
    {
        if (usage == 0) return;
        if (!HidToWindowsVkMapper.TryMapConsumerUsageToVk(usage, out var vk)) return;
        SendKey(vk, 0);
        SendKey(vk, KEYEVENTF_KEYUP);
    }

    public void ExecuteSystemAction(SystemActionCode action)
    {
        switch (action)
        {
            case SystemActionCode.Lock:
                LockWorkStation();
                break;
            case SystemActionCode.ShowDesktop:
                TapChord([HidToWindowsVkMapper.VK_LWIN, (ushort)'D']);
                break;
            case SystemActionCode.SwitchApp:
                TapChord([HidToWindowsVkMapper.VK_LMENU, 0x09]); // Alt+Tab
                break;
            case SystemActionCode.TaskManager:
                TapChord([HidToWindowsVkMapper.VK_LCONTROL, HidToWindowsVkMapper.VK_LSHIFT, 0x1B]); // Ctrl+Shift+Esc
                break;
            case SystemActionCode.Screenshot:
                TapChord([HidToWindowsVkMapper.VK_LWIN, HidToWindowsVkMapper.VK_LSHIFT, (ushort)'S']);
                break;
            case SystemActionCode.Sleep:
                SetSuspendState(false, false, false);
                break;
            case SystemActionCode.Restart:
                Process.Start(new ProcessStartInfo("shutdown", "/r /t 0") { CreateNoWindow = true, UseShellExecute = false });
                break;
            case SystemActionCode.Shutdown:
                Process.Start(new ProcessStartInfo("shutdown", "/s /t 0") { CreateNoWindow = true, UseShellExecute = false });
                break;
        }
    }

    public void ReleaseAllInputs()
    {
        SetMouseButtons(0);
        lock (_lock)
        {
            foreach (var vk in _heldVks.ToArray())
            {
                SendKey(vk, KEYEVENTF_KEYUP | (HidToWindowsVkMapper.IsExtendedKey(vk) ? KEYEVENTF_EXTENDEDKEY : 0));
            }
            _heldVks.Clear();
        }
    }

    private static void TapChord(ushort[] vks)
    {
        foreach (var vk in vks)
            SendKey(vk, HidToWindowsVkMapper.IsExtendedKey(vk) ? KEYEVENTF_EXTENDEDKEY : 0);
        for (var i = vks.Length - 1; i >= 0; i--)
            SendKey(vks[i], KEYEVENTF_KEYUP | (HidToWindowsVkMapper.IsExtendedKey(vks[i]) ? KEYEVENTF_EXTENDEDKEY : 0));
    }

    private static void SendMouse(int dx, int dy, int mouseData, uint flags)
    {
        var input = new INPUT
        {
            type = INPUT_MOUSE,
            U = new InputUnion { mi = new MOUSEINPUT { dx = dx, dy = dy, mouseData = unchecked((uint)mouseData), dwFlags = flags } }
        };
        SendInput(1, [input], Marshal.SizeOf<INPUT>());
    }

    private static void SendKey(ushort vk, uint flags)
    {
        var input = BuildKeyInput(vk, 0, flags);
        SendInput(1, [input], Marshal.SizeOf<INPUT>());
    }

    private static INPUT BuildKeyInput(ushort vk, ushort scan, uint flags) => new()
    {
        type = INPUT_KEYBOARD,
        U = new InputUnion { ki = new KEYBDINPUT { wVk = vk, wScan = scan, dwFlags = flags } }
    };

    [DllImport("user32.dll", SetLastError = true)]
    private static extern uint SendInput(uint nInputs, INPUT[] pInputs, int cbSize);

    [DllImport("user32.dll")]
    private static extern bool LockWorkStation();

    [DllImport("powrprof.dll", SetLastError = true)]
    private static extern bool SetSuspendState(bool hibernate, bool forceCritical, bool disableWakeEvent);

    [StructLayout(LayoutKind.Sequential)]
    private struct INPUT { public uint type; public InputUnion U; }

    [StructLayout(LayoutKind.Explicit)]
    private struct InputUnion
    {
        [FieldOffset(0)] public MOUSEINPUT mi;
        [FieldOffset(0)] public KEYBDINPUT ki;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct MOUSEINPUT
    {
        public int dx, dy;
        public uint mouseData, dwFlags, time;
        public nuint dwExtraInfo;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct KEYBDINPUT
    {
        public ushort wVk, wScan;
        public uint dwFlags, time;
        public nuint dwExtraInfo;
    }
}
