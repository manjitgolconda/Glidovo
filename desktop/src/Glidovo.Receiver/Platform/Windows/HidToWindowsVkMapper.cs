namespace Glidovo.Receiver.Platform.Windows;

/// <summary>
/// Maps USB HID Usage Page 0x07 (Keyboard/Keypad) and Consumer Page 0x0C usages to Win32 VK codes.
/// </summary>
public static class HidToWindowsVkMapper
{
    public const ushort VK_LCONTROL = 0xA2;
    public const ushort VK_LSHIFT = 0xA0;
    public const ushort VK_LMENU = 0xA4;
    public const ushort VK_LWIN = 0x5B;
    public const ushort VK_RCONTROL = 0xA3;
    public const ushort VK_RSHIFT = 0xA1;
    public const ushort VK_RMENU = 0xA5;
    public const ushort VK_RWIN = 0x5C;

    private static readonly (byte Bit, ushort Vk)[] ModifierMap =
    [
        (0x01, VK_LCONTROL),
        (0x02, VK_LSHIFT),
        (0x04, VK_LMENU),
        (0x08, VK_LWIN),
        (0x10, VK_RCONTROL),
        (0x20, VK_RSHIFT),
        (0x40, VK_RMENU),
        (0x80, VK_RWIN)
    ];

    public static IReadOnlyList<ushort> DecodeModifiers(byte modByte)
    {
        var list = new List<ushort>(4);
        foreach (var (bit, vk) in ModifierMap)
        {
            if ((modByte & bit) != 0) list.Add(vk);
        }
        return list;
    }

    public static bool TryMapHidKeyToVk(byte usage, out ushort vk)
    {
        vk = 0;
        if (usage is >= 0x04 and <= 0x1D) { vk = (ushort)('A' + (usage - 0x04)); return true; }
        if (usage is >= 0x1E and <= 0x26) { vk = (ushort)('1' + (usage - 0x1E)); return true; }
        if (usage == 0x27) { vk = '0'; return true; }
        if (usage is >= 0x3A and <= 0x45) { vk = (ushort)(0x70 + (usage - 0x3A)); return true; } // F1–F12

        vk = usage switch
        {
            0x28 => 0x0D, // Enter
            0x29 => 0x1B, // Escape
            0x2A => 0x08, // Backspace
            0x2B => 0x09, // Tab
            0x2C => 0x20, // Space
            0x2D => 0xBD, // -
            0x2E => 0xBB, // =
            0x2F => 0xDB, // [
            0x30 => 0xDD, // ]
            0x31 => 0xDC, // \
            0x33 => 0xBA, // ;
            0x34 => 0xDE, // '
            0x35 => 0xC0, // `
            0x36 => 0xBC, // ,
            0x37 => 0xBE, // .
            0x38 => 0xBF, // /
            0x39 => 0x14, // Caps Lock
            0x46 => 0x2C, // PrintScreen
            0x47 => 0x91, // Scroll Lock
            0x48 => 0x13, // Pause
            0x49 => 0x2D, // Insert
            0x4A => 0x24, // Home
            0x4B => 0x21, // Page Up
            0x4C => 0x2E, // Delete
            0x4D => 0x23, // End
            0x4E => 0x22, // Page Down
            0x4F => 0x27, // Right
            0x50 => 0x25, // Left
            0x51 => 0x28, // Down
            0x52 => 0x26, // Up
            0x53 => 0x90, // Num Lock
            0x54 => 0x6F, // Numpad /
            0x55 => 0x6A, // Numpad *
            0x56 => 0x6D, // Numpad -
            0x57 => 0x6B, // Numpad +
            0x58 => 0x0D, // Numpad Enter
            0x59 => 0x61, // Numpad 1
            0x5A => 0x62, // Numpad 2
            0x5B => 0x63, // Numpad 3
            0x5C => 0x64, // Numpad 4
            0x5D => 0x65, // Numpad 5
            0x5E => 0x66, // Numpad 6
            0x5F => 0x67, // Numpad 7
            0x60 => 0x68, // Numpad 8
            0x61 => 0x69, // Numpad 9
            0x62 => 0x60, // Numpad 0
            0x63 => 0x6E, // Numpad .
            0x65 => 0x5D, // Apps / Menu
            _ => 0
        };
        return vk != 0;
    }

    public static bool TryMapConsumerUsageToVk(ushort usage, out ushort vk)
    {
        vk = usage switch
        {
            0x00B5 => 0xB0, // Next Track
            0x00B6 => 0xB1, // Prev Track
            0x00B7 => 0xB2, // Stop
            0x00CD => 0xB3, // Play / Pause
            0x00E2 => 0xAD, // Mute
            0x00E9 => 0xAF, // Volume Up
            0x00EA => 0xAE, // Volume Down
            0x0221 => 0xAA, // AC Search
            0x0223 => 0xAC, // AC Home
            0x0224 => 0xA6, // AC Back
            _ => 0
        };
        return vk != 0;
    }

    public static bool IsExtendedKey(ushort vk) => vk is
        0x21 or 0x22 or 0x23 or 0x24 or
        0x25 or 0x26 or 0x27 or 0x28 or
        0x2D or 0x2E or 0x5B or 0x5C or
        0x5D or 0xA3 or 0xA5 or 0x6F;
}
