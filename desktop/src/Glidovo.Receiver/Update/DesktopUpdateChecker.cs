using System.Net.Http;
using System.Text.Json;

namespace Glidovo.Receiver.Update;

public static class DesktopUpdateChecker
{
    public static async Task<(bool HasUpdate, string LatestTag, string Message)> CheckAsync(string currentVersion)
    {
        try
        {
            using var client = new HttpClient { Timeout = TimeSpan.FromSeconds(8) };
            client.DefaultRequestHeaders.UserAgent.ParseAdd($"Glidovo-Desktop-Receiver/{currentVersion}");
            client.DefaultRequestHeaders.Accept.ParseAdd("application/vnd.github+json");
            var res = await client.GetAsync(Program.LatestReleaseApiUrl).ConfigureAwait(false);
            if (!res.IsSuccessStatusCode)
                return (false, "", $"GitHub returned HTTP {(int)res.StatusCode}.");

            var json = await res.Content.ReadAsStringAsync().ConfigureAwait(false);
            using var doc = JsonDocument.Parse(json);
            var tag = doc.RootElement.GetProperty("tag_name").GetString() ?? "";
            var cur = ParseParts(currentVersion);
            var lat = ParseParts(tag);
            for (var i = 0; i < Math.Max(cur.Length, lat.Length); i++)
            {
                var cv = i < cur.Length ? cur[i] : 0;
                var lv = i < lat.Length ? lat[i] : 0;
                if (cv < lv) return (true, tag, $"Update available: {tag}");
                if (cv > lv) break;
            }
            return (false, tag, $"You're up to date ({tag}).");
        }
        catch (Exception ex)
        {
            return (false, "", $"Update check failed: {ex.Message}");
        }
    }

    private static int[] ParseParts(string v) =>
        v.Trim().TrimStart('v', 'V').Split('-')[0]
            .Split('.')
            .Select(p => int.TryParse(p, out var n) ? n : 0)
            .ToArray();
}
