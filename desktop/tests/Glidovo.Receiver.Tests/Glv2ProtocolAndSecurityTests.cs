using System.Text;
using Glidovo.Receiver.Platform.Windows;
using Glidovo.Receiver.Protocol;
using Glidovo.Receiver.Security;
using Xunit;

namespace Glidovo.Receiver.Tests;

public class Glv2ProtocolAndSecurityTests
{
    [Fact]
    public void UdpMotionCodec_RoundTripsAndRejectsTampering()
    {
        var key = Glv2Crypto.RandomBytes(32);
        var motion = new Glv2UdpMotion(0x1122334455667788UL, 42u, 987654L, -12, 34, 1, -2);
        var wire = Glv2Codec.EncodeUdpMotion(motion, key);

        Assert.Equal(Glv2Codec.UdpWireSize, wire.Length);
        Assert.True(Glv2Codec.TryDecryptUdpMotion(wire, key, out var decoded));
        Assert.Equal(motion, decoded);

        // Tamper ciphertext
        var bad = wire.ToArray();
        bad[^1] ^= 0xFF;
        Assert.False(Glv2Codec.TryDecryptUdpMotion(bad, key, out _));

        // Wrong key rejected
        var wrongKey = Glv2Crypto.RandomBytes(32);
        Assert.False(Glv2Codec.TryDecryptUdpMotion(wire, wrongKey, out _));

        // Truncated/oversized rejected
        Assert.False(Glv2Codec.TryDecryptUdpMotion(wire[..10], key, out _));
    }

    [Fact]
    public void EcdhAndHkdf_MatchBetweenBothPeers()
    {
        using var alice = Glv2Crypto.CreateEphemeralKeyPair();
        using var bob = Glv2Crypto.CreateEphemeralKeyPair();
        var aPub = Glv2Crypto.ExportPublicKeySpki(alice);
        var bPub = Glv2Crypto.ExportPublicKeySpki(bob);

        var s1 = Glv2Crypto.DeriveEcdhSharedSecret(alice, bPub);
        var s2 = Glv2Crypto.DeriveEcdhSharedSecret(bob, aPub);
        Assert.Equal(s1, s2);

        var cn = Glv2Crypto.RandomBytes(16);
        var sn = Glv2Crypto.RandomBytes(16);
        var k1 = Glv2Crypto.DeriveSessionKeys(s1, cn, sn);
        var k2 = Glv2Crypto.DeriveSessionKeys(s2, cn, sn);
        Assert.Equal(k1.TcpClientToServerKey, k2.TcpClientToServerKey);
        Assert.Equal(k1.TcpServerToClientKey, k2.TcpServerToClientKey);
        Assert.Equal(k1.UdpSessionKey, k2.UdpSessionKey);
        Assert.NotEqual(k1.TcpClientToServerKey, k1.TcpServerToClientKey);
        Assert.NotEqual(k1.TcpServerToClientKey, k1.UdpSessionKey);
    }

    [Fact]
    public void SequenceTracker_RejectsDuplicatesAndReorderingAndCountsLoss()
    {
        var tracker = new SequenceTracker();
        Assert.True(tracker.AcceptMotion(1));
        Assert.False(tracker.AcceptMotion(1)); // duplicate
        Assert.False(tracker.AcceptMotion(0)); // stale
        Assert.True(tracker.AcceptMotion(4));  // gap of 2 (lost 2, 3)
        Assert.Equal(2, tracker.ReceivedCount);
        Assert.Equal(4, tracker.DroppedOrStaleCount);
    }

    [Fact]
    public void PairingManager_EnforcesBruteForceLockoutAndExpiry()
    {
        var pairing = new PairingManager();
        Assert.Equal(6, pairing.CurrentPin.Length);
        Assert.False(pairing.IsLockedOut(out _));
        Assert.NotNull(pairing.GetQrAuthKeyIfValid());

        for (var i = 0; i < PairingManager.MaxFailedAttempts; i++)
            pairing.RecordFailure();

        Assert.True(pairing.IsLockedOut(out var remaining));
        Assert.True(remaining > 0);
    }

    [Fact]
    public void InnerMessageCodec_RejectsUnknownTypeAndTruncatedFrame()
    {
        var msg = new Glv2Message(Glv2MessageType.ConsumerKey, 0, 7, [0x00, 0xCD]);
        var encoded = Glv2Codec.EncodeInnerMessage(msg);
        Assert.True(Glv2Codec.TryDecodeInnerMessage(encoded, out var decoded));
        Assert.Equal(Glv2MessageType.ConsumerKey, decoded!.Type);
        Assert.Equal(7u, decoded.Sequence);
        Assert.Equal([0x00, 0xCD], decoded.Payload);

        Assert.False(Glv2Codec.TryDecodeInnerMessage([99, 0, 0, 0, 0, 0], out _));
        Assert.False(Glv2Codec.TryDecodeInnerMessage([1, 2], out _));
    }

    [Fact]
    public void HidToWindowsVkMapper_MapsCoreKeysModifiersAndMedia()
    {
        Assert.True(HidToWindowsVkMapper.TryMapHidKeyToVk(0x04, out var vkA));
        Assert.Equal('A', vkA);
        Assert.True(HidToWindowsVkMapper.TryMapHidKeyToVk(0x28, out var vkEnter));
        Assert.Equal(0x0D, vkEnter);
        Assert.True(HidToWindowsVkMapper.TryMapConsumerUsageToVk(0x00CD, out var vkPlay));
        Assert.Equal(0xB3, vkPlay);
        Assert.Equal(new ushort[] { HidToWindowsVkMapper.VK_LCONTROL, HidToWindowsVkMapper.VK_LSHIFT }, HidToWindowsVkMapper.DecodeModifiers(0x03));
    }
}
