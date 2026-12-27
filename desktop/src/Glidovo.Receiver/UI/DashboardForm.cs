using Glidovo.Receiver.Core;
using Glidovo.Receiver.Network;
using Glidovo.Receiver.Platform.Windows;
using Glidovo.Receiver.Security;
using Glidovo.Receiver.Update;
using QRCoder;

namespace Glidovo.Receiver.UI;

internal sealed class DashboardForm : Form
{
    private static readonly Color BgBlack = Color.FromArgb(0, 0, 0);
    private static readonly Color CardBg = Color.FromArgb(16, 16, 16);
    private static readonly Color SurfaceHigh = Color.FromArgb(24, 24, 24);
    private static readonly Color AccentRed = Color.FromArgb(255, 49, 49);
    private static readonly Color TextWhite = Color.FromArgb(255, 255, 255);
    private static readonly Color TextMuted = Color.FromArgb(160, 160, 160);

    private readonly HybridReceiverServer _server;
    private readonly TrustedDeviceStore _trustStore;
    private readonly PairingManager _pairing;
    private readonly Func<IReadOnlyList<string>> _getLogs;

    private readonly Label _statusLabel;
    private readonly Label _ipPortLabel;
    private readonly Label _pinLabel;
    private readonly Label _statsLabel;
    private readonly PictureBox _qrBox;
    private readonly Button _toggleBtn;
    private readonly Button _disconnectBtn;
    private readonly ListBox _trustedList;
    private readonly TextBox _logBox;
    private readonly CheckBox _startupCheck;
    private readonly System.Windows.Forms.Timer _refreshTimer;

    public bool AllowClose { get; set; }

    public DashboardForm(
        HybridReceiverServer server,
        TrustedDeviceStore trustStore,
        PairingManager pairing,
        Func<IReadOnlyList<string>> getLogs)
    {
        _server = server;
        _trustStore = trustStore;
        _pairing = pairing;
        _getLogs = getLogs;

        Text = $"{Program.AppName} v{Program.AppVersion}";
        Size = new Size(760, 620);
        MinimumSize = new Size(720, 580);
        BackColor = BgBlack;
        ForeColor = TextWhite;
        StartPosition = FormStartPosition.CenterScreen;
        Font = new Font("Segoe UI", 9.5f);

        // Header
        var title = new Label
        {
            Text = "Glidovo Desktop Receiver",
            Font = new Font("Segoe UI", 16f, FontStyle.Bold),
            ForeColor = TextWhite,
            Location = new Point(20, 16),
            AutoSize = true
        };
        var subtitle = new Label
        {
            Text = $"v{Program.AppVersion}  ·  Developed by {Program.Developer}  ·  {Program.Organisation}",
            ForeColor = AccentRed,
            Location = new Point(22, 46),
            AutoSize = true
        };
        Controls.Add(title);
        Controls.Add(subtitle);

        // Status Card
        var statusCard = MakeCard(20, 80, 704, 108);
        _statusLabel = new Label { Text = "Status: Stopped", Font = new Font("Segoe UI", 11f, FontStyle.Bold), ForeColor = TextWhite, Location = new Point(14, 12), AutoSize = true };
        _ipPortLabel = new Label { Text = "IP: —   Port: —", ForeColor = TextMuted, Location = new Point(14, 38), AutoSize = true };
        _statsLabel = new Label { Text = "UDP: 0 recv / 0 dropped  ·  TCP: 0 msgs", ForeColor = TextMuted, Location = new Point(14, 62), AutoSize = true };

        _toggleBtn = MakeButton("Stop Receiver", 456, 16, 118, 34, AccentRed);
        _toggleBtn.Click += (_, _) => { if (_server.IsRunning) _server.Stop(); else _server.Start(HybridReceiverServer.DefaultPort); RefreshUi(); };
        _disconnectBtn = MakeButton("Disconnect", 582, 16, 106, 34, SurfaceHigh);
        _disconnectBtn.Click += (_, _) => { _server.DisconnectActive(); RefreshUi(); };

        var updateBtn = MakeButton("Check Updates", 566, 58, 122, 32, SurfaceHigh);
        updateBtn.Click += async (_, _) => await CheckUpdatesAsync(updateBtn);

        statusCard.Controls.AddRange([_statusLabel, _ipPortLabel, _statsLabel, _toggleBtn, _disconnectBtn, updateBtn]);
        Controls.Add(statusCard);

        // Left: QR & PIN Card
        var qrCard = MakeCard(20, 200, 320, 250);
        var qrTitle = new Label { Text = "Pair via QR Code or PIN", Font = new Font("Segoe UI", 10.5f, FontStyle.Bold), ForeColor = TextWhite, Location = new Point(14, 10), AutoSize = true };
        _qrBox = new PictureBox { Location = new Point(80, 38), Size = new Size(160, 160), SizeMode = PictureBoxSizeMode.Zoom, BackColor = Color.White };
        _pinLabel = new Label { Text = "PIN: ------", Font = new Font("Consolas", 13f, FontStyle.Bold), ForeColor = AccentRed, Location = new Point(14, 206), AutoSize = true };
        var refreshPinBtn = MakeButton("New Code", 206, 203, 98, 32, SurfaceHigh);
        refreshPinBtn.Click += (_, _) => { _pairing.Rotate(); RenderQr(); };
        qrCard.Controls.AddRange([qrTitle, _qrBox, _pinLabel, refreshPinBtn]);
        Controls.Add(qrCard);

        // Right: Trusted Devices Card
        var trustCard = MakeCard(354, 200, 370, 250);
        var trustTitle = new Label { Text = "Trusted Devices", Font = new Font("Segoe UI", 10.5f, FontStyle.Bold), ForeColor = TextWhite, Location = new Point(14, 10), AutoSize = true };
        _trustedList = new ListBox
        {
            Location = new Point(14, 38),
            Size = new Size(342, 146),
            BackColor = SurfaceHigh,
            ForeColor = TextWhite,
            BorderStyle = BorderStyle.FixedSingle
        };
        var revokeBtn = MakeButton("Revoke Selected", 14, 196, 140, 34, AccentRed);
        revokeBtn.Click += (_, _) => RevokeSelected();
        _startupCheck = new CheckBox
        {
            Text = "Launch at Windows startup",
            ForeColor = TextMuted,
            Location = new Point(168, 202),
            AutoSize = true,
            Checked = WindowsStartupManager.IsEnabled()
        };
        _startupCheck.CheckedChanged += (_, _) =>
        {
            try { WindowsStartupManager.SetEnabled(_startupCheck.Checked); }
            catch (Exception ex) { MessageBox.Show(ex.Message, Program.AppName); }
        };
        trustCard.Controls.AddRange([trustTitle, _trustedList, revokeBtn, _startupCheck]);
        Controls.Add(trustCard);

        // Bottom: Diagnostic Logs
        var logCard = MakeCard(20, 462, 704, 106);
        var logTitle = new Label { Text = "Diagnostic Logs", Font = new Font("Segoe UI", 9.5f, FontStyle.Bold), ForeColor = TextMuted, Location = new Point(14, 8), AutoSize = true };
        _logBox = new TextBox
        {
            Location = new Point(14, 28),
            Size = new Size(676, 66),
            Multiline = true,
            ReadOnly = true,
            ScrollBars = ScrollBars.Vertical,
            BackColor = BgBlack,
            ForeColor = TextMuted,
            BorderStyle = BorderStyle.FixedSingle,
            Font = new Font("Consolas", 8.5f)
        };
        logCard.Controls.AddRange([logTitle, _logBox]);
        Controls.Add(logCard);

        FormClosing += (_, e) =>
        {
            if (!AllowClose)
            {
                e.Cancel = true;
                Hide();
            }
        };

        _refreshTimer = new System.Windows.Forms.Timer { Interval = 1000 };
        _refreshTimer.Tick += (_, _) => RefreshUi();
        _refreshTimer.Start();

        RenderQr();
        RefreshUi();
    }

    public void RefreshUi()
    {
        var stats = _server.GetStats();
        var ips = NetworkInterfaceHelper.GetLocalIPv4Addresses().Select(ip => ip.ToString()).ToList();
        _statusLabel.Text = stats.IsConnected
            ? $"Connected: {stats.ConnectedDeviceName} ({stats.ConnectedIp}) · {TimeSpan.FromSeconds(stats.ConnectedDurationSeconds):hh\\:mm\\:ss}"
            : stats.IsRunning ? "Listening — Ready to Pair or Reconnect" : "Stopped";
        _statusLabel.ForeColor = stats.IsConnected ? Color.FromArgb(54, 229, 140) : stats.IsRunning ? TextWhite : TextMuted;
        _ipPortLabel.Text = $"Local IP(s): {(ips.Count > 0 ? string.Join(", ", ips) : "None")}   ·   Port: {_server.Port}";
        _statsLabel.Text = $"UDP: {stats.UdpPacketsReceived} recv / {stats.UdpDroppedOrStale} dropped   ·   TCP: {stats.TcpMessagesReceived} msgs";
        _toggleBtn.Text = _server.IsRunning ? "Stop Receiver" : "Start Receiver";
        _disconnectBtn.Enabled = stats.IsConnected;

        if (_pairing.IsExpired())
        {
            _pairing.Rotate();
            RenderQr();
        }
        _pinLabel.Text = $"PIN: {_pairing.CurrentPin}";

        var devices = _trustStore.ListDevices();
        if (_trustedList.Items.Count != devices.Count)
        {
            _trustedList.Items.Clear();
            foreach (var d in devices)
                _trustedList.Items.Add(new DeviceListItem(d.DeviceId, $"{d.DeviceName}  ({d.LastSeen.LocalDateTime:g})"));
        }
    }

    public void RefreshLogs()
    {
        _logBox.Lines = _getLogs().ToArray();
        _logBox.SelectionStart = _logBox.TextLength;
        _logBox.ScrollToCaret();
    }

    private void RenderQr()
    {
        var ips = NetworkInterfaceHelper.GetLocalIPv4Addresses().Select(ip => ip.ToString()).ToList();
        var json = _pairing.BuildQrPayloadJson(_trustStore.ServerId, NetworkInterfaceHelper.GetDisplayDeviceName(), _server.Port, ips);
        using var generator = new QRCodeGenerator();
        using var data = generator.CreateQrCode(json, QRCodeGenerator.ECCLevel.M);
        using var code = new QRCode(data);
        var old = _qrBox.Image;
        _qrBox.Image = code.GetGraphic(6);
        old?.Dispose();
        _pinLabel.Text = $"PIN: {_pairing.CurrentPin}";
    }

    private void RevokeSelected()
    {
        if (_trustedList.SelectedItem is not DeviceListItem item) return;
        _server.RevokeAndDisconnect(item.DeviceId);
        RefreshUi();
    }

    private async Task CheckUpdatesAsync(Button btn)
    {
        btn.Enabled = false;
        btn.Text = "Checking…";
        var (_, _, msg) = await DesktopUpdateChecker.CheckAsync(Program.AppVersion);
        btn.Enabled = true;
        btn.Text = "Check Updates";
        MessageBox.Show(this, msg, Program.AppName, MessageBoxButtons.OK, MessageBoxIcon.Information);
    }

    private static Panel MakeCard(int x, int y, int w, int h) => new()
    {
        Location = new Point(x, y),
        Size = new Size(w, h),
        BackColor = CardBg,
        BorderStyle = BorderStyle.FixedSingle
    };

    private static Button MakeButton(string text, int x, int y, int w, int h, Color bg) => new()
    {
        Text = text,
        Location = new Point(x, y),
        Size = new Size(w, h),
        BackColor = bg,
        ForeColor = TextWhite,
        FlatStyle = FlatStyle.Flat,
        FlatAppearance = { BorderSize = 0 }
    };

    private sealed record DeviceListItem(string DeviceId, string Label)
    {
        public override string ToString() => Label;
    }
}
