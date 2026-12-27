namespace Glidovo.Receiver.Core;

public enum SystemActionCode : byte
{
    Lock = 1,
    ShowDesktop = 2,
    SwitchApp = 3,
    TaskManager = 4,
    Screenshot = 5,
    Sleep = 6,
    Restart = 7,
    Shutdown = 8
}

/// <summary>
/// Cross-platform input injection abstraction so Linux and macOS backends can be plugged in
/// without modifying the GLV2 networking, pairing, or session engine.
/// </summary>
public interface IPlatformInputController
{
    void MoveRelative(int dx, int dy, int wheelTicks, int panTicks);
    void SetMouseButtons(int buttonMask);
    void ApplyHidKeyboardReport(ReadOnlySpan<byte> report8Bytes);
    void SendUnicodeText(string text);
    void SendConsumerUsage(ushort usage);
    void ExecuteSystemAction(SystemActionCode action);
    void ReleaseAllInputs();
}
