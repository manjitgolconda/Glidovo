using System.Runtime.InteropServices;

namespace AirLinkReceiver.Input;

/// <summary>
/// Safe Win32 SendInput wrapper for relative mouse motion, scroll, buttons, and virtual keys.
/// Automatically tracks held buttons/keys so `ReleaseAllInputs()` clears everything on disconnect.
/// </summary>
public sealed class Win32SendInput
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
    private const uint MOUSEEVENTF_WHEEL = 0x0800;
    private const uint MOUSEEVENTF_HWHEEL = 0x1000;
    private const uint KEYEVENTF_KEYUP = 0x0002;

    private int _heldButtons;
    private readonly HashSet<ushort> _heldKeys = new();

    public void MoveRelative(int dx, int dy, int wheelTicks, int panTicks)
    {
        if (dx != 0 || dy != 0) SendMouse(dx, dy, 0, MOUSEEVENTF_MOVE);
        if (wheelTicks != 0) SendMouse(0, 0, wheelTicks * 120, MOUSEEVENTF_WHEEL);
        if (panTicks != 0) SendMouse(0, 0, panTicks * 120, MOUSEEVENTF_HWHEEL);
    }

    public void SetMouseButtons(int newMask)
    {
        var diff = newMask ^ _heldButtons;
        if (diff == 0) return;
        if ((diff & 0x01) != 0) SendMouse(0, 0, 0, (newMask & 0x01) != 0 ? MOUSEEVENTF_LEFTDOWN : MOUSEEVENTF_LEFTUP);
        if ((diff & 0x02) != 0) SendMouse(0, 0, 0, (newMask & 0x02) != 0 ? MOUSEEVENTF_RIGHTDOWN : MOUSEEVENTF_RIGHTUP);
        if ((diff & 0x04) != 0) SendMouse(0, 0, 0, (newMask & 0x04) != 0 ? MOUSEEVENTF_MIDDLEDOWN : MOUSEEVENTF_MIDDLEUP);
        _heldButtons = newMask;
    }

    public void SetKeyState(ushort vk, bool down)
    {
        if (down)
        {
            _heldKeys.Add(vk);
            SendKey(vk, 0);
        }
        else if (_heldKeys.Remove(vk))
        {
            SendKey(vk, KEYEVENTF_KEYUP);
        }
    }

    public void ReleaseAllInputs()
    {
        SetMouseButtons(0);
        foreach (var vk in _heldKeys.ToArray()) SendKey(vk, KEYEVENTF_KEYUP);
        _heldKeys.Clear();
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
        var input = new INPUT
        {
            type = INPUT_KEYBOARD,
            U = new InputUnion { ki = new KEYBDINPUT { wVk = vk, dwFlags = flags } }
        };
        SendInput(1, [input], Marshal.SizeOf<INPUT>());
    }

    [DllImport("user32.dll", SetLastError = true)]
    private static extern uint SendInput(uint nInputs, INPUT[] pInputs, int cbSize);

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
