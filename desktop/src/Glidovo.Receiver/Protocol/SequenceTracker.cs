namespace Glidovo.Receiver.Protocol;

/// <summary>
/// Wrap-safe 32-bit sequence tracker rejecting stale, reordered, or duplicate UDP motion packets.
/// </summary>
public sealed class SequenceTracker
{
    private bool _hasMotion;
    private uint _lastMotion;
    public long ReceivedCount { get; private set; }
    public long DroppedOrStaleCount { get; private set; }

    public bool AcceptMotion(uint seq)
    {
        if (!_hasMotion)
        {
            _hasMotion = true;
            _lastMotion = seq;
            ReceivedCount++;
            return true;
        }

        var diff = unchecked((int)(seq - _lastMotion));
        if (diff <= 0)
        {
            DroppedOrStaleCount++;
            return false;
        }

        if (diff > 1)
        {
            DroppedOrStaleCount += diff - 1;
        }

        _lastMotion = seq;
        ReceivedCount++;
        return true;
    }

    public void Reset()
    {
        _hasMotion = false;
        _lastMotion = 0;
        ReceivedCount = 0;
        DroppedOrStaleCount = 0;
    }
}
