using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;

namespace Glidovo.Receiver.Core;

/// <summary>
/// Enumerates active local IPv4 addresses across Wi-Fi, Ethernet, and Mobile Hotspot interfaces.
/// Never assumes a fixed hotspot subnet or IP address.
/// </summary>
public static class NetworkInterfaceHelper
{
    public static IReadOnlyList<IPAddress> GetLocalIPv4Addresses()
    {
        var results = new List<(int Priority, IPAddress Ip)>();
        try
        {
            foreach (var nic in NetworkInterface.GetAllNetworkInterfaces())
            {
                if (nic.OperationalStatus != OperationalStatus.Up) continue;
                if (nic.NetworkInterfaceType is NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel) continue;

                var desc = nic.Description.ToLowerInvariant();
                if (desc.Contains("virtualbox") || desc.Contains("vmware") || desc.Contains("hyper-v") && !desc.Contains("wi-fi"))
                    continue;

                var props = nic.GetIPProperties();
                var hasGateway = props.GatewayAddresses.Any(g => g.Address.AddressFamily == AddressFamily.InterNetwork && !g.Address.Equals(IPAddress.Any));
                var priority = nic.NetworkInterfaceType switch
                {
                    NetworkInterfaceType.Wireless80211 => hasGateway ? 0 : 1,
                    NetworkInterfaceType.Ethernet => hasGateway ? 2 : 3,
                    _ => hasGateway ? 4 : 5
                };

                foreach (var ua in props.UnicastAddresses)
                {
                    if (ua.Address.AddressFamily != AddressFamily.InterNetwork) continue;
                    var bytes = ua.Address.GetAddressBytes();
                    // Skip loopback (127.*) and link-local APIPA (169.254.*)
                    if (bytes[0] == 127 || (bytes[0] == 169 && bytes[1] == 254)) continue;
                    results.Add((priority, ua.Address));
                }
            }
        }
        catch
        {
            // Return whatever was discovered
        }

        return results
            .OrderBy(x => x.Priority)
            .Select(x => x.Ip)
            .Distinct()
            .ToList();
    }

    public static string GetDisplayDeviceName() => Environment.MachineName;

    public static string GetOsLabel() =>
        OperatingSystem.IsWindows() ? "Windows" :
        OperatingSystem.IsMacOS() ? "macOS" :
        OperatingSystem.IsLinux() ? "Linux" : "Desktop";
}
