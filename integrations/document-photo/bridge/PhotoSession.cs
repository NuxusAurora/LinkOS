using System;
using System.Collections;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Web.Script.Serialization;

namespace LinkOS.DocumentPhoto {
    // Only the existing authenticated business API is reachable through this adapter.
    public interface IPhotoApi {
        IDictionary<string, object> Call(string method, string path, object body);
    }
    public sealed class LocalPhotoApi : IPhotoApi {
        readonly string directory;
        readonly JavaScriptSerializer json = new JavaScriptSerializer { MaxJsonLength = 1048576 };
        public LocalPhotoApi(string directory) { this.directory = Path.GetFullPath(directory); }
        public static string DefaultDirectory { get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "dev.linkos.desktop"); } }
        public IDictionary<string, object> Call(string method, string path, object body) {
            var manifest = Path.Combine(directory, "local-api.json");
            if (new FileInfo(manifest).Length > 32768 || (File.GetAttributes(manifest) & FileAttributes.ReparsePoint) != 0) throw new InvalidOperationException("LinkOS API清单不可用");
            var descriptor = json.Deserialize<Dictionary<string, object>>(File.ReadAllText(manifest, Encoding.UTF8));
            var endpoint = Convert.ToString(descriptor["base_url"]);
            if (Convert.ToInt32(descriptor["version"]) != 1 || Convert.ToInt32(descriptor["pid"]) <= 0 || !Regex.IsMatch(endpoint, @"\Ahttp://127\.0\.0\.1:[1-9][0-9]{0,4}\z") || new Uri(endpoint).Port > 65535) throw new InvalidOperationException("LinkOS API清单无效");
            byte[] plain = ProtectedData.Unprotect(Convert.FromBase64String(Convert.ToString(descriptor["token_dpapi"])), null, DataProtectionScope.CurrentUser);
            try {
                var token = Encoding.ASCII.GetString(plain);
                if (!Regex.IsMatch(token, @"\A[0-9a-f]{64}\z")) throw new InvalidOperationException("LinkOS API凭据无效");
                var request = (HttpWebRequest)WebRequest.Create(endpoint + path);
                request.Proxy = null; request.AllowAutoRedirect = false; request.Method = method;
                request.Timeout = 35000; request.ReadWriteTimeout = 35000;
                request.Headers[HttpRequestHeader.Authorization] = "Bearer " + token;
                if (body != null) {
                    byte[] data = Encoding.UTF8.GetBytes(json.Serialize(body));
                    if (data.Length > 16384) throw new InvalidOperationException("请求过大");
                    request.ContentType = "application/json"; request.ContentLength = data.Length;
                    using (var output = request.GetRequestStream()) output.Write(data, 0, data.Length);
                }
                using (var response = (HttpWebResponse)request.GetResponse()) {
                    if (response.StatusCode != HttpStatusCode.OK) throw new InvalidOperationException("LinkOS请求被拒绝");
                    using (var input = response.GetResponseStream()) using (var data = new MemoryStream()) {
                        byte[] buffer = new byte[8192]; int count;
                        while ((count = input.Read(buffer, 0, buffer.Length)) > 0) { if (data.Length + count > 1048576) throw new InvalidOperationException("LinkOS响应过大"); data.Write(buffer, 0, count); }
                        return json.Deserialize<Dictionary<string, object>>(Encoding.UTF8.GetString(data.ToArray()));
                    }
                }
            } finally { Array.Clear(plain, 0, plain.Length); }
        }
    }
    public sealed class PhotoSession : IDisposable {
        readonly IPhotoApi api;
        readonly Stopwatch elapsed = Stopwatch.StartNew();
        readonly TimeSpan timeout;
        string request = "", device = "";
        bool closed, completed;
        public PhotoSession(IPhotoApi api, TimeSpan timeout) { this.api = api; this.timeout = timeout; }
        public static string Text(IDictionary<string, object> row, string key) { object value; return row.TryGetValue(key, out value) ? Convert.ToString(value) : ""; }
        public static IEnumerable<IDictionary<string, object>> Rows(IDictionary<string, object> value, string key) {
            object rows; if (!value.TryGetValue(key, out rows) || !(rows is IEnumerable)) yield break;
            foreach (object item in (IEnumerable)rows) { var row = item as IDictionary<string, object>; if (row != null) yield return row; }
        }
        public string[] Devices() {
            object list; var result = new List<string>();
            if (api.Call("GET", "/v1/peripherals", null).TryGetValue("devices", out list) && list is IEnumerable) foreach (object item in (IEnumerable)list) {
                string id = Convert.ToString(item); if (Regex.IsMatch(id, @"\A[0-9a-f]{64}\z") && !result.Contains(id)) result.Add(id);
            }
            return result.ToArray();
        }
        public void Begin(string selected) {
            if (closed || request.Length != 0 || !Regex.IsMatch(selected, @"\A[0-9a-f]{64}\z")) throw new InvalidOperationException("拍照请求无效");
            device = selected;
            var response = api.Call("POST", "/v1/peripherals/request", new { device = device, op = "photo", entry = "", offset = 0, audio = (int?)null });
            request = Text(response, "request");
            if (!Regex.IsMatch(request, @"\A[0-9a-f]{32}\z")) { closed = true; throw new InvalidOperationException("拍照请求未被接受"); }
        }
        public string Poll() {
            if (closed || request.Length == 0) throw new InvalidOperationException("拍照请求已结束");
            if (elapsed.Elapsed > timeout) { Cancel(); throw new TimeoutException("等待手机拍照超时"); }
            var snapshot = api.Call("GET", "/v1/peripherals", null);
            var row = Rows(snapshot, "requests").FirstOrDefault(r => Text(r, "id") == request && Text(r, "device") == device && Text(r, "op") == "photo");
            if (row == null) { Cancel(); throw new InvalidOperationException("手机连接或拍照请求已失效"); }
            string phase = Text(row, "phase");
            if (phase == "completed") { string path = ValidatePhoto(Text(row, "location")); completed = true; return path; }
            if (phase == "failed" || phase == "cancelled" || phase == "rejected" || phase == "stopped") { closed = true; throw new InvalidOperationException("手机拍照已取消或失败"); }
            return null;
        }
        public void Copy() {
            if (closed || !completed) throw new InvalidOperationException("照片尚未接收完成");
            api.Call("POST", "/v1/peripherals/copy-photo", new { id = request });
        }
        public void Cancel() {
            if (closed) return; closed = true;
            if (request.Length != 0 && !completed) {
                try { api.Call("POST", "/v1/peripherals/request", new { device = device, op = "stop", entry = request, offset = 0, audio = (int?)null }); } catch { /* bounded best effort; phone Hub also owns session/timeout cleanup */ }
            }
        }
        public static string ValidatePhoto(string value) {
            if (String.IsNullOrEmpty(value) || !Path.IsPathRooted(value) || value.StartsWith(@"\\", StringComparison.Ordinal) || value.IndexOf(':', 2) >= 0) throw new InvalidOperationException("照片位置无效");
            string path = Path.GetFullPath(value);
            for (string current = path; !String.IsNullOrEmpty(current); current = Path.GetDirectoryName(current)) if ((File.GetAttributes(current) & FileAttributes.ReparsePoint) != 0) throw new InvalidOperationException("照片路径不允许链接");
            var info = new FileInfo(path);
            if (!info.Exists || info.Length < 4 || info.Length > 32 * 1024 * 1024) throw new InvalidOperationException("照片不可读取或过大");
            using (var input = File.OpenRead(path)) { if (input.ReadByte() != 255 || input.ReadByte() != 216) throw new InvalidOperationException("照片格式无效"); }
            return path;
        }
        public void Dispose() { Cancel(); }
    }
}
