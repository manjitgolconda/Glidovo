using System.Net;
using System.Security.Cryptography;
using AirLinkReceiver.Network;
using AirLinkReceiver.Protocol;

namespace AirLinkReceiver.UI;

internal sealed class TrayApplicationContext : ApplicationContext
{
    private readonly NotifyIcon _tray;
    private readonly UdpReceiverServer _server;
    private readonly ToolStripMenuItem _statusItem;
    private readonly string _pin;

    public TrayApplicationContext()
    {
        _pin = RandomNumberGenerator.GetInt32(100000, 999999).ToString();
        _statusItem = new ToolStripMenuItem($"Status: Stopped | PIN: {_pin}") { Enabled = false };
        _server = new UdpReceiverServer(ApprovePeer, UpdateStatus);

        var menu = new ContextMenuStrip();
        menu.Items.Add(_statusItem);
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("Start Receiver", null, (_, _) => StartServer());
        menu.Items.Add("Disconnect Peer", null, (_, _) => _server.DisconnectPeer());
        menu.Items.Add("Stop Receiver", null, (_, _) => _server.Stop());
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("Exit", null, (_, _) => { _server.Dispose(); _tray.Visible = false; ExitThread(); });

        _tray = new NotifyIcon
        {
            Icon = SystemIcons.Application,
            Text = "AirLink Receiver",
            ContextMenuStrip = menu,
            Visible = true
        };
    }

    private void StartServer()
    {
        var salt = new byte[16];
        RandomNumberGenerator.Fill(salt);
        var key = AesGcmCipher.DeriveSessionKey(_pin, salt);
        _server.Start(key);
    }

    private bool ApprovePeer(IPEndPoint peer)
    {
        var result = MessageBox.Show(
            $"Allow AirLink device at {peer.Address} to send mouse/keyboard input?",
            "AirLink Pairing Approval",
            MessageBoxButtons.YesNo,
            MessageBoxIcon.Question);
        return result == DialogResult.Yes;
    }

    private void UpdateStatus(string msg) =>
        _statusItem.Text = $"Status: {msg} | PIN: {_pin}";
}
