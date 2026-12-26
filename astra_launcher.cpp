// astra_launcher.cpp - installer + launcher for "Astra Visuals"
// (Minecraft 1.21.4 + Fabric + Fabric API + mod, auto-download, icon, shortcut)
//
// Build (MinGW, из корня проекта):
//   g++ -std=c++17 -static -static-libgcc -static-libstdc++ astra_launcher.cpp -o astra_launcher.exe -lurlmon -lole32 -luuid -lshell32
//   g++ -std=c++17 -static -static-libgcc -static-libstdc++ astra_launcher.cpp -o astra_setup.exe    -lurlmon -lole32 -luuid -lshell32
//
// Flags: --console  --game-dir <p>  --assets-all  --reinstall  --no-install  --no-launch
//        --profile <id>  --icon-url <url>

#define UNICODE
#define _UNICODE
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <shlobj.h>
#include <urlmon.h>
#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstring>
#include <cstdlib>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <map>
#include <set>
#include <sstream>
#include <string>
#include <vector>

namespace fs = std::filesystem;
static const char* MC_VER = "1.21.4";

/* ===================== mini JSON ===================== */
struct J {
    enum Type { NUL, BOOL, NUM, STR, ARR, OBJ } type = NUL;
    bool b = false;
    double num = 0;
    std::string s;
    std::vector<J> arr;
    std::map<std::string, J> obj;

    const J* at(const std::string& k) const {
        if (type != OBJ) return nullptr;
        auto it = obj.find(k);
        return it == obj.end() ? nullptr : &it->second;
    }
    std::string str(const std::string& k, const std::string& def = "") const {
        const J* v = at(k);
        return (v && v->type == STR) ? v->s : def;
    }
};

struct JP {
    std::string src;
    size_t i = 0;
    explicit JP(const std::string& s) : src(s) {}
    void ws() { while (i < src.size() && std::isspace((unsigned char)src[i])) ++i; }

    J parse() {
        ws(); if (i >= src.size()) return {};
        char c = src[i];
        if (c == '{') return object();
        if (c == '[') return array();
        if (c == '"') { J j; j.type = J::STR; j.s = string(); return j; }
        if (c == 't') { i += 4; J j; j.type = J::BOOL; j.b = true; return j; }
        if (c == 'f') { i += 5; J j; j.type = J::BOOL; j.b = false; return j; }
        if (c == 'n') { i += 4; return {}; }
        return number();
    }
    J object() {
        J j; j.type = J::OBJ; ++i; ws();
        if (i < src.size() && src[i] == '}') { ++i; return j; }
        while (i < src.size()) {
            ws(); std::string k = string(); ws();
            if (i < src.size() && src[i] == ':') ++i;
            j.obj[k] = parse(); ws();
            if (i < src.size() && src[i] == ',') { ++i; continue; }
            if (i < src.size() && src[i] == '}') { ++i; break; }
            ++i;
        }
        return j;
    }
    J array() {
        J j; j.type = J::ARR; ++i; ws();
        if (i < src.size() && src[i] == ']') { ++i; return j; }
        while (i < src.size()) {
            j.arr.push_back(parse()); ws();
            if (i < src.size() && src[i] == ',') { ++i; continue; }
            if (i < src.size() && src[i] == ']') { ++i; break; }
            ++i;
        }
        return j;
    }
    std::string string() {
        std::string r; if (i < src.size() && src[i] == '"') ++i;
        while (i < src.size()) {
            char c = src[i++];
            if (c == '"') break;
            if (c == '\\' && i < src.size()) {
                char e = src[i++];
                if (e == 'n') r += '\n';
                else if (e == 't') r += '\t';
                else if (e == 'u' && i + 4 <= src.size()) {
                    unsigned cp = (unsigned)std::stoul(src.substr(i, 4), nullptr, 16); i += 4;
                    if (cp < 0x80) r += (char)cp;
                    else if (cp < 0x800) { r += (char)(0xC0 | (cp >> 6)); r += (char)(0x80 | (cp & 0x3F)); }
                    else { r += (char)(0xE0 | (cp >> 12)); r += (char)(0x80 | ((cp >> 6) & 0x3F)); r += (char)(0x80 | (cp & 0x3F)); }
                } else r += e;
            } else r += c;
        }
        return r;
    }
    J number() {
        J j; j.type = J::NUM; size_t st = i;
        while (i < src.size() && (std::isdigit((unsigned char)src[i]) || src[i] == '-' || src[i] == '+'
            || src[i] == '.' || src[i] == 'e' || src[i] == 'E')) ++i;
        try { j.num = std::stod(src.substr(st, i - st)); } catch (...) {}
        return j;
    }
};

/* ===================== helpers ===================== */
static fs::path g_logFile;

static void logLine(const std::string& s) {
    std::cout << s << "\n";
    if (!g_logFile.empty()) {
        std::ofstream f(g_logFile, std::ios::app);
        if (f) f << s << "\n";
    }
}
static std::string readFile(const fs::path& p) {
    std::ifstream f(p, std::ios::binary);
    if (!f) return {};
    std::stringstream ss; ss << f.rdbuf();
    return ss.str();
}
static bool writeFile(const fs::path& p, const std::string& data) {
    std::error_code ec;
    if (!p.parent_path().empty()) fs::create_directories(p.parent_path(), ec);
    std::ofstream f(p, std::ios::binary);
    if (!f) return false;
    f.write(data.data(), (std::streamsize)data.size());
    return (bool)f;
}
static std::wstring widen(const std::string& s) {
    if (s.empty()) return L"";
    int n = MultiByteToWideChar(CP_UTF8, 0, s.data(), (int)s.size(), nullptr, 0);
    std::wstring w((size_t)n, L'\0');
    MultiByteToWideChar(CP_UTF8, 0, s.data(), (int)s.size(), w.data(), n);
    return w;
}
static std::string utf8(const std::wstring& w) {
    if (w.empty()) return {};
    int n = WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), nullptr, 0, nullptr, nullptr);
    std::string s((size_t)n, '\0');
    WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), s.data(), n, nullptr, nullptr);
    return s;
}
static std::string lower(std::string s) {
    for (char& c : s) c = (char)std::tolower((unsigned char)c);
    return s;
}
static bool endsWith(const std::string& s, const std::string& suf) {
    return s.size() >= suf.size() && s.compare(s.size() - suf.size(), suf.size(), suf) == 0;
}
static std::vector<std::string> split(const std::string& s, char d) {
    std::vector<std::string> out; std::string cur;
    for (char c : s) { if (c == d) { out.push_back(cur); cur.clear(); } else cur += c; }
    out.push_back(cur); return out;
}
static std::string replaceAll(std::string s, const std::string& from, const std::string& to) {
    size_t p = 0;
    while ((p = s.find(from, p)) != std::string::npos) { s.replace(p, from.size(), to); p += to.size(); }
    return s;
}
static int runProcess(const std::vector<std::string>& args, const std::string& cwd) {
    std::wstring cmd;
    for (size_t i = 0; i < args.size(); ++i) {
        if (i) cmd += L' ';
        cmd += L'"'; cmd += widen(args[i]); cmd += L'"';
    }
    std::vector<wchar_t> buf(cmd.begin(), cmd.end());
    buf.push_back(0);
    std::wstring wcwd = widen(cwd);
    STARTUPINFOW si{}; si.cb = sizeof(si);
    PROCESS_INFORMATION pi{};
    if (!CreateProcessW(nullptr, buf.data(), nullptr, nullptr, TRUE, 0, nullptr,
                        wcwd.empty() ? nullptr : wcwd.c_str(), &si, &pi)) {
        logLine("[!] CreateProcess failed: " + std::to_string(GetLastError()));
        return 1;
    }
    WaitForSingleObject(pi.hProcess, INFINITE);
    DWORD code = 0; GetExitCodeProcess(pi.hProcess, &code);
    CloseHandle(pi.hProcess); CloseHandle(pi.hThread);
    return (int)code;
}
static fs::path selfExe() {
    wchar_t buf[MAX_PATH * 4];
    DWORD n = GetModuleFileNameW(nullptr, buf, MAX_PATH * 4);
    return fs::path(std::wstring(buf, n));
}

/* ===================== downloads ===================== */
static bool download(const std::string& url, const fs::path& dest, bool skipIfExists) {
    std::error_code ec;
    if (skipIfExists && fs::exists(dest, ec) && fs::file_size(dest, ec) > 0) return true;
    if (!dest.parent_path().empty()) fs::create_directories(dest.parent_path(), ec);
    std::wstring wu = widen(url), wd = dest.wstring();
    HRESULT hr = URLDownloadToFileW(nullptr, wu.c_str(), wd.c_str(), 0, nullptr);
    if (hr != S_OK || !fs::exists(dest, ec)) {
        fs::remove(dest, ec);
        return false;
    }
    return true;
}

/* ===================== icon ===================== */
static std::vector<BYTE> makeAstraIcon(int S) {
    std::vector<BYTE> pm((size_t)S * S * 4, 0);
    for (int y = 0; y < S; y++) {
        for (int x = 0; x < S; x++) {
            double dx = x + 0.5 - S * 0.5;
            double dy = y + 0.5 - S * 0.5;
            double d = std::sqrt(dx * dx + dy * dy);
            double edge = S * 0.5 - 0.5;
            int r = 0, g = 0, b = 0, a = 0;
            if (d <= edge) {
                double t = (double)y / (S - 1);
                r = (int)(0x7C + (0x22 - 0x7C) * t);
                g = (int)(0x5C + (0xD3 - 0x5C) * t);
                b = (int)(0xFF + (0xEE - 0xFF) * t);
                a = 255;
                double m = std::fabs(dx) + std::fabs(dy);
                double R = S * 0.31;
                if (m <= R && m >= R * 0.6) { r = g = b = 255; }
                else if (m < R * 0.6) { r /= 3; g /= 3; b /= 3; }
                if (d > edge - 1.6) { r = g = b = 255; }
            }
            size_t idx = ((size_t)y * S + x) * 4;
            pm[idx + 0] = (BYTE)b; pm[idx + 1] = (BYTE)g; pm[idx + 2] = (BYTE)r; pm[idx + 3] = (BYTE)a;
        }
    }
    const int hdr = 40;
    const int xorSize = S * S * 4;
    const int maskRow = ((S + 31) / 32) * 4;
    const int maskSize = maskRow * S;
    const int imgSize = hdr + xorSize + maskSize;
    std::vector<BYTE> img((size_t)imgSize, 0);
    auto put32 = [&](int o, DWORD v) { std::memcpy(&img[o], &v, 4); };
    auto put16 = [&](int o, WORD v) { std::memcpy(&img[o], &v, 2); };
    put32(0, 40);
    put32(4, (DWORD)S);
    put32(8, (DWORD)(S * 2));
    put16(12, 1);
    put16(14, 32);
    for (int y = 0; y < S; y++) {
        int srcRow = S - 1 - y;
        std::memcpy(&img[hdr + (size_t)y * S * 4], &pm[(size_t)srcRow * S * 4], (size_t)S * 4);
    }
    std::vector<BYTE> ico((size_t)22 + imgSize, 0);
    ico[2] = 1;                                  // type = icon
    ico[4] = 1;                                  // count = 1
    ico[6] = (BYTE)(S >= 256 ? 0 : S);           // width
    ico[7] = (BYTE)(S >= 256 ? 0 : S);           // height
    ico[10] = 1;                                 // planes
    ico[12] = 32;                                // bpp
    DWORD sz = (DWORD)imgSize, off = 22;
    std::memcpy(&ico[14], &sz, 4);
    std::memcpy(&ico[18], &off, 4);
    std::memcpy(&ico[22], img.data(), (size_t)imgSize);
    return ico;
}

#pragma pack(push, 1)
struct GRPICONDIR {
    WORD res, type, count;
    BYTE w, h, colors, rsv;
    WORD planes, bpp;
    DWORD bytes;
    WORD id;
};
#pragma pack(pop)

static bool embedIcoBytes(const std::vector<BYTE>& ico, const fs::path& exe) {
    if (ico.size() < 22) return false;
    WORD type = 0, count = 0;
    std::memcpy(&type, &ico[2], 2);
    std::memcpy(&count, &ico[4], 2);
    if (type != 1 || count < 1) return false;
    DWORD imgSize = 0, imgOff = 0;
    std::memcpy(&imgSize, &ico[14], 4);
    std::memcpy(&imgOff, &ico[18], 4);
    if ((size_t)imgOff + imgSize > ico.size()) return false;

    HANDLE h = BeginUpdateResourceW(exe.wstring().c_str(), FALSE);
    if (!h) return false;

    bool ok = true;
    if (!UpdateResourceW(h, RT_ICON, (LPCWSTR)(ULONG_PTR)1,
                         MAKELANGID(LANG_NEUTRAL, SUBLANG_NEUTRAL),
                         (LPVOID)(ico.data() + imgOff), imgSize)) ok = false;

    GRPICONDIR g{};
    g.type = 1; g.count = 1;
    g.w = ico[6]; g.h = ico[7];
    g.planes = 1; g.bpp = 32;
    g.bytes = imgSize; g.id = 1;
    if (!UpdateResourceW(h, RT_GROUP_ICON, (LPCWSTR)(ULONG_PTR)1,
                         MAKELANGID(LANG_NEUTRAL, SUBLANG_NEUTRAL),
                         &g, sizeof(g))) ok = false;

    EndUpdateResourceW(h, ok ? FALSE : TRUE);
    return ok;
}

static bool embedIcoFile(const fs::path& icoFile, const fs::path& exe) {
    std::string b = readFile(icoFile);
    if (b.size() < 22) return false;
    std::vector<BYTE> v(b.begin(), b.end());
    return embedIcoBytes(v, exe);
}

/* ===================== shortcut ===================== */
static const GUID MY_CLSID_ShellLink = { 0x00021401, 0, 0, { 0xC0, 0, 0, 0, 0, 0, 0, 0x46 } };
static const GUID MY_IID_IShellLinkW = { 0x000214F9, 0, 0, { 0xC0, 0, 0, 0, 0, 0, 0, 0x46 } };
static const GUID MY_IID_IPersistFile = { 0x0000010B, 0, 0, { 0xC0, 0, 0, 0, 0, 0, 0, 0x46 } };

static bool makeShortcut(const fs::path& exe, const fs::path& lnk, const std::wstring& desc) {
    IShellLinkW* sl = nullptr;
    if (FAILED(CoCreateInstance(MY_CLSID_ShellLink, nullptr, CLSCTX_INPROC_SERVER,
                                MY_IID_IShellLinkW, (void**)&sl))) return false;
    sl->SetPath(exe.wstring().c_str());
    sl->SetWorkingDirectory(exe.parent_path().wstring().c_str());
    sl->SetDescription(desc.c_str());
    sl->SetIconLocation(exe.wstring().c_str(), 0);
    sl->SetShowCmd(SW_SHOWMINNOACTIVE);

    IPersistFile* pf = nullptr;
    bool ok = false;
    if (SUCCEEDED(sl->QueryInterface(MY_IID_IPersistFile, (void**)&pf))) {
        ok = SUCCEEDED(pf->Save(lnk.wstring().c_str(), TRUE));
        pf->Release();
    }
    sl->Release();
    return ok;
}

/* ===================== rules / libraries ===================== */
static bool rulesAllow(const J& lib) {
    const J* rules = lib.at("rules");
    if (!rules || rules->type != J::ARR) return true;
    bool allow = false;
    for (const J& r : rules->arr) {
        std::string action = r.str("action", "allow");
        bool match = true;
        const J* os = r.at("os");
        if (os && os->type == J::OBJ) {
            std::string name = os->str("name");
            if (!name.empty() && name != "windows") match = false;
            const J* arch = os->at("arch");
            if (arch && arch->type == J::STR) {
                std::string a = arch->s;
                if (a != "x86_64" && a != "amd64" && a != "arm64" && a != "aarch64") match = false;
                if (a == "arm64" || a == "aarch64") match = false;   // we assume x64
            }
        }
        if (match) allow = (action == "allow");
    }
    return allow;
}

static int downloadLibraries(const J& root, const fs::path& gd, bool force,
                             std::vector<fs::path>& nativeJars, std::vector<fs::path>& cp) {
    const J* libs = root.at("libraries");
    if (!libs || libs->type != J::ARR) return 0;
    int count = 0;
    for (const J& lib : libs->arr) {
        if (!rulesAllow(lib)) continue;
        std::string name = lib.str("name");
        std::string path, url;
        const J* dl = lib.at("downloads");
        if (dl && dl->type == J::OBJ) {
            const J* art = dl->at("artifact");
            if (art && art->type == J::OBJ) { path = art->str("path"); url = art->str("url"); }
        }
        if (path.empty()) {
            auto p = split(name, ':');
            if (p.size() < 3) continue;
            path = replaceAll(p[0], ".", "/") + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2];
            if (p.size() > 3) path += "-" + p[3];
            path += ".jar";
            std::string base = lib.str("url", "https://libraries.minecraft.net/");
            if (!base.empty() && base.back() != '/') base += '/';
            url = base + path;
        }
        if (url.empty()) continue;
        fs::path dest = gd / "libraries" / fs::path(path);
        if (download(url, dest, !force)) count++;
        if (name.find("natives-windows") != std::string::npos) nativeJars.push_back(dest);
    }
    return count;
}

static void extractNatives(const std::vector<fs::path>& jars, const fs::path& nativesDir) {
    if (jars.empty()) return;
    std::error_code ec;
    fs::create_directories(nativesDir, ec);
    auto q = [](std::string s) {
        std::string o;
        for (char c : s) { if (c == '\'') o += "''"; else o += c; }
        return o;
    };
    std::string ps = "Add-Type -AssemblyName System.IO.Compression.FileSystem\r\n";
    std::string dest = utf8(nativesDir.wstring());
    for (auto& j : jars) {
        ps += "try { $z=[IO.Compression.ZipFile]::OpenRead('" + q(utf8(j.wstring())) + "'); "
              "foreach($e in $z.Entries){ if($e.Name -like '*.dll'){ "
              "[IO.Compression.ZipFileExtensions]::ExtractToFile($e, (Join-Path '" + q(dest) + "' $e.Name), $true) } }; "
              "$z.Dispose() } catch {}\r\n";
    }
    fs::path ps1 = nativesDir / "_extract.ps1";
    writeFile(ps1, ps);
    runProcess({"powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", utf8(ps1.wstring())}, "");
    fs::remove(ps1, ec);
}

/* ===================== mod deploy ===================== */
static fs::path findModJar(const fs::path& exeDir) {
    std::error_code ec;
    auto scan = [&](const fs::path& dir) -> fs::path {
        if (!fs::exists(dir, ec)) return {};
        for (auto& e : fs::directory_iterator(dir, ec)) {
            std::string lo = lower(e.path().filename().string());
            if (endsWith(lo, ".jar") && lo.find("astra-visuals") == 0 && !endsWith(lo, "-sources.jar"))
                return e.path();
        }
        return {};
    };
    fs::path j = scan(exeDir);
    if (!j.empty()) return j;
    j = scan(exeDir / "build" / "libs");
    if (!j.empty()) return j;
    return {};
}

static bool deployMod(const fs::path& gd, const fs::path& exeDir) {
    fs::path jar = findModJar(exeDir);
    if (jar.empty()) { logLine("[!] astra-visuals-*.jar not found near launcher"); return false; }
    std::error_code ec;
    fs::path mods = gd / "mods";
    fs::create_directories(mods, ec);
    for (auto& e : fs::directory_iterator(mods, ec)) {
        std::string lo = lower(e.path().filename().string());
        if (lo.find("astra") == 0 && endsWith(lo, ".jar")) fs::remove(e.path(), ec);
    }
    fs::path dst = mods / jar.filename();
    fs::copy_file(jar, dst, fs::copy_options::overwrite_existing, ec);
    logLine("[+] mod -> " + utf8(dst.wstring()));
    return fs::exists(dst, ec);
}

/* ===================== fabric api ===================== */
static bool downloadFabricApi(const fs::path& gd, bool force) {
    std::error_code ec;
    fs::path meta = gd / "versions" / "fabric-api.maven-metadata.xml";
    if (!download("https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml",
                  meta, false)) {
        logLine("[!] cannot get Fabric API metadata");
        return false;
    }
    std::string xml = readFile(meta);
    std::string needle = std::string("+") + MC_VER + "</version>";
    std::string ver, best;
    size_t p = 0;
    while ((p = xml.find("<version>", p)) != std::string::npos) {
        size_t e = xml.find("</version>", p);
        if (e == std::string::npos) break;
        std::string v = xml.substr(p + 9, e - (p + 9));
        if (v.find(needle) != std::string::npos) best = v;
        p = e + 10;
    }
    if (best.empty()) { logLine("[!] no Fabric API for " + std::string(MC_VER)); return false; }
    ver = best;
    std::string base = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/" + ver + "/";
    std::string fn = "fabric-api-" + ver + ".jar";
    fs::path dst = gd / "mods" / fs::path(fn);
    if (!download(base + fn, dst, !force)) { logLine("[!] cannot download Fabric API " + ver); return false; }
    logLine("[+] fabric-api -> " + utf8(dst.wstring()));
    return true;
}

/* ===================== install ===================== */
static int downloadAssets(const J& root, const fs::path& gd, bool force, bool allAssets) {
    const J* ai = root.at("assetIndex");
    if (!ai) return 0;
    std::string id = ai->str("id"), url = ai->str("url");
    if (id.empty() || url.empty()) return 0;
    fs::path idx = gd / "assets" / "indexes" / (id + ".json");
    if (!download(url, idx, !force)) { logLine("[!] cannot download asset index"); return 0; }
    J ix = JP(readFile(idx)).parse();
    const J* objs = ix.at("objects");
    if (!objs || objs->type != J::OBJ) return 0;

    int done = 0, fail = 0;
    size_t total = objs->obj.size();
    for (auto& kv : objs->obj) {
        const std::string& key = kv.first;
        if (!allAssets && endsWith(key, ".ogg")) continue;
        std::string hash = kv.second.str("hash");
        if (hash.size() < 3) continue;
        std::string pre = hash.substr(0, 2);
        fs::path dest = gd / "assets" / "objects" / pre / hash;
        if (!download("https://resources.download.minecraft.net/" + pre + "/" + hash, dest, !force)) fail++;
        done++;
        if (done % 200 == 0)
            logLine("[*] assets " + std::to_string(done) + "/" + std::to_string(total));
    }
    logLine("[+] assets done (" + std::to_string(done) + ", failed " + std::to_string(fail) + ")");
    return done;
}

static bool doInstall(const fs::path& gd, const fs::path& exeDir, bool force, bool allAssets) {
    std::error_code ec;
    logLine("[*] install into: " + utf8(gd.wstring()));
    fs::create_directories(gd / "versions", ec);
    fs::create_directories(gd / "libraries", ec);
    fs::create_directories(gd / "mods", ec);
    fs::create_directories(gd / "assets" / "indexes", ec);
    fs::create_directories(gd / "assets" / "objects", ec);
    fs::create_directories(gd / "config" / "astra-visual", ec);
    fs::create_directories(gd / "config" / "astra-cheat", ec);

    /* 1. manifest */
    fs::path mf = gd / "versions" / "version_manifest.json";
    if (!download("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json", mf, !force)) {
        logLine("[!] cannot download version manifest"); return false;
    }
    J man = JP(readFile(mf)).parse();
    std::string vurl;
    if (const J* vs = man.at("versions"); vs && vs->type == J::ARR)
        for (const J& v : vs->arr) if (v.str("id") == MC_VER) { vurl = v.str("url"); break; }
    if (vurl.empty()) { logLine("[!] 1.21.4 not in manifest"); return false; }

    /* 2. version json + client jar */
    fs::path vdir = gd / "versions" / MC_VER;
    fs::path vjson = vdir / (std::string(MC_VER) + ".json");
    if (!download(vurl, vjson, !force)) { logLine("[!] cannot download 1.21.4.json"); return false; }
    J root = JP(readFile(vjson)).parse();

    std::string clientUrl;
    if (const J* dl = root.at("downloads"))
        if (const J* cl = dl->at("client")) clientUrl = cl->str("url");
    if (clientUrl.empty()) { logLine("[!] no client url in version json"); return false; }
    fs::path cjar = vdir / (std::string(MC_VER) + ".jar");
    if (!download(clientUrl, cjar, !force)) { logLine("[!] cannot download client jar"); return false; }
    logLine("[+] client: " + utf8(cjar.wstring()));

    /* 3. vanilla libraries + natives list */
    std::vector<fs::path> nativeJars, cpDummy;
    int nlibs = downloadLibraries(root, gd, force, nativeJars, cpDummy);
    logLine("[+] libraries: " + std::to_string(nlibs) + " (" + std::to_string(nativeJars.size()) + " native)");

    /* 4. assets */
    downloadAssets(root, gd, force, allAssets);

    /* 5. fabric loader profile */
    fs::path lf = gd / "versions" / "fabric-loader.json";
    if (!download("https://meta.fabricmc.net/v2/versions/loader/" + std::string(MC_VER), lf, false)) {
        logLine("[!] cannot reach meta.fabricmc.net"); return false;
    }
    J la = JP(readFile(lf)).parse();
    std::string loader;
    if (la.type == J::ARR && !la.arr.empty())
        if (const J* l = la.arr[0].at("loader")) loader = l->str("version");
    if (loader.empty()) { logLine("[!] no fabric loader version"); return false; }

    std::string purl = "https://meta.fabricmc.net/v2/versions/loader/" + std::string(MC_VER)
                       + "/" + loader + "/profile/json";
    fs::path ptmp = gd / "versions" / "fabric-profile.json";
    if (!download(purl, ptmp, false)) { logLine("[!] cannot download fabric profile"); return false; }
    J prof = JP(readFile(ptmp)).parse();
    std::string pid = prof.str("id");
    if (pid.empty()) { logLine("[!] fabric profile has no id"); return false; }
    fs::path pdir = gd / "versions" / pid;
    fs::create_directories(pdir, ec);
    fs::copy_file(ptmp, pdir / (pid + ".json"), fs::copy_options::overwrite_existing, ec);
    int flib = downloadLibraries(prof, gd, force, nativeJars, cpDummy);
    logLine("[+] fabric loader " + loader + " (profile " + pid + ", libs " + std::to_string(flib) + ")");

    /* 6. natives */
    extractNatives(nativeJars, vdir / "natives");

    /* 7. mods */
    deployMod(gd, exeDir);
    downloadFabricApi(gd, force);

    writeFile(gd / "versions" / ".astra_installed", "ok");
    logLine("[*] install complete");
    return true;
}

static bool looksInstalled(const fs::path& gd) {
    std::error_code ec;
    if (!fs::exists(gd / "versions" / MC_VER / (std::string(MC_VER) + ".jar"), ec)) return false;
    bool fabric = false;
    if (fs::exists(gd / "versions", ec)) {
        for (auto& e : fs::directory_iterator(gd / "versions", ec)) {
            std::string n = lower(e.path().filename().string());
            if (n.find("fabric") != std::string::npos && n.find(MC_VER) != std::string::npos) { fabric = true; break; }
        }
    }
    if (!fabric) return false;
    bool api = false, mod = false;
    if (fs::exists(gd / "mods", ec)) {
        for (auto& e : fs::directory_iterator(gd / "mods", ec)) {
            std::string lo = lower(e.path().filename().string());
            if (lo.find("fabric-api") == 0) api = true;
            if (lo.find("astra") == 0 && endsWith(lo, ".jar")) mod = true;
        }
    }
    return api && mod;
}

/* ===================== version profile + launch ===================== */
struct Profile {
    std::string mainClass, assetIndex, parent;
    std::vector<std::string> cp, gameArgs, jvmArgs;
};

static void collectLibs(const J& root, const fs::path& gd, std::vector<std::string>& cp) {
    const J* libs = root.at("libraries");
    if (!libs || libs->type != J::ARR) return;
    for (const J& lib : libs->arr) {
        if (!rulesAllow(lib)) continue;
        std::string path;
        const J* dl = lib.at("downloads");
        if (dl && dl->type == J::OBJ) {
            const J* art = dl->at("artifact");
            if (art && art->type == J::OBJ) path = art->str("path");
        }
        if (path.empty()) {
            auto p = split(lib.str("name"), ':');
            if (p.size() < 3) continue;
            path = replaceAll(p[0], ".", "/") + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2];
            if (p.size() > 3) path += "-" + p[3];
            path += ".jar";
        }
        fs::path full = gd / "libraries" / fs::path(path);
        std::error_code ec;
        if (fs::exists(full, ec)) cp.push_back(utf8(full.wstring()));
    }
}

static bool loadProfile(const fs::path& gd, const std::string& id, Profile& out, int depth = 0) {
    fs::path js = gd / "versions" / id / (id + ".json");
    std::error_code ec;
    if (!fs::exists(js, ec)) return false;
    std::string txt = readFile(js);
    if (txt.empty()) return false;
    J root = JP(txt).parse();

    std::string parent = root.str("inheritsFrom");
    if (!parent.empty() && depth < 4) {
        out.parent = parent;
        loadProfile(gd, parent, out, depth + 1);
    }

    fs::path jar = gd / "versions" / id / (id + ".jar");
    if (fs::exists(jar, ec)) out.cp.push_back(utf8(jar.wstring()));

    collectLibs(root, gd, out.cp);

    std::string mc = root.str("mainClass");
    if (!mc.empty()) out.mainClass = mc;

    const J* ai = root.at("assetIndex");
    if (ai && ai->type == J::OBJ) {
        std::string v = ai->str("id");
        if (!v.empty()) out.assetIndex = v;
    }
    const J* args = root.at("arguments");
    if (args && args->type == J::OBJ) {
        const J* g = args->at("game");
        if (g && g->type == J::ARR) for (const J& e : g->arr) if (e.type == J::STR) out.gameArgs.push_back(e.s);
        const J* jv = args->at("jvm");
        if (jv && jv->type == J::ARR) for (const J& e : jv->arr) if (e.type == J::STR) out.jvmArgs.push_back(e.s);
    }
    std::string legacy = root.str("minecraftArguments");
    if (!legacy.empty())
        for (auto& t : split(legacy, ' ')) if (!t.empty()) out.gameArgs.push_back(t);

    return true;
}

static std::string detectFabricProfile(const fs::path& gd) {
    std::error_code ec;
    std::vector<std::string> all;
    fs::path vdir = gd / "versions";
    if (!fs::exists(vdir, ec)) return {};
    for (auto& e : fs::directory_iterator(vdir, ec)) {
        std::string n = e.path().filename().string();
        if (lower(n).find("fabric") != std::string::npos) {
            if (n.find(MC_VER) != std::string::npos) return n;
            all.push_back(n);
        }
    }
    return all.empty() ? std::string() : all.back();
}

static int doLaunch(const fs::path& gd, const std::string& profileArg, bool console) {
    std::string profile = profileArg.empty() ? detectFabricProfile(gd) : profileArg;
    if (profile.empty()) { logLine("[!] no Fabric profile found"); return 1; }

    Profile p;
    if (!loadProfile(gd, profile, p) || p.mainClass.empty()) {
        logLine("[!] cannot read profile " + profile);
        return 1;
    }
    std::vector<std::string> cp;
    std::set<std::string> seen;
    for (auto& c : p.cp) if (seen.insert(c).second) cp.push_back(c);
    std::string cpStr;
    for (size_t i = 0; i < cp.size(); ++i) { if (i) cpStr += ';'; cpStr += cp[i]; }

    std::string jarOwner = p.parent.empty() ? profile : p.parent;
    std::string natives = utf8((gd / "versions" / jarOwner / "natives").wstring());

    std::map<std::string, std::string> vars = {
        {"auth_player_name", "Steve"},
        {"version_name", profile},
        {"game_directory", utf8(gd.wstring())},
        {"assets_root", utf8((gd / "assets").wstring())},
        {"assets_index_name", p.assetIndex},
        {"auth_uuid", "00000000000000000000000000000000"},
        {"auth_access_token", "0"},
        {"auth_session", "0"},
        {"clientid", "0"},
        {"auth_xuid", "0"},
        {"user_type", "legacy"},
        {"version_type", "release"},
        {"natives_directory", natives},
        {"launcher_name", "astra_launcher"},
        {"launcher_version", "2.0"},
        {"classpath", cpStr},
        {"library_directory", utf8((gd / "libraries").wstring())}
    };
    auto subst = [&](std::string s) {
        for (auto& kv : vars) s = replaceAll(s, "${" + kv.first + "}", kv.second);
        return s;
    };

    std::vector<std::string> cmd;
    cmd.push_back(console ? "java.exe" : "javaw.exe");
    cmd.push_back("-Xms512M");
    cmd.push_back("-Xmx2G");
    cmd.push_back("-XX:+UseG1GC");
    for (auto& a : p.jvmArgs) cmd.push_back(subst(a));
    cmd.push_back(p.mainClass);
    for (auto& a : p.gameArgs) cmd.push_back(subst(a));

    logLine("[*] profile: " + profile);
    logLine("[*] classpath entries: " + std::to_string(cp.size()));
    logLine("[*] starting...");
    return runProcess(cmd, utf8(gd.wstring()));
}

/* ===================== setup: icon + shortcut ===================== */
static void doSetup(const fs::path& exeDir, const std::string& iconUrl, const fs::path& gd) {
    fs::path self = selfExe();
    fs::path launcher = exeDir / "astra_launcher.exe";
    std::error_code ec;

    if (!fs::exists(launcher, ec)) {
        fs::copy_file(self, launcher, fs::copy_options::overwrite_existing, ec);
        logLine("[+] launcher copied: " + utf8(launcher.wstring()));
    }

    // mod jar -> рядом с лаунчером, чтобы он мог его задеплоить
    if (fs::exists(gd, ec)) {} // noop
    fs::path jar = findModJar(exeDir);
    if (!jar.empty()) {
        logLine("[*] mod jar: " + utf8(jar.wstring()));
    }

    // icon
    fs::path icoPath = exeDir / "astra.ico";
    bool icoOk = false;
    if (!iconUrl.empty()) {
        icoOk = download(iconUrl, icoPath, false);
    }
    if (!icoOk) {
        std::vector<BYTE> ico = makeAstraIcon(32);
        icoOk = writeFile(icoPath, std::string((const char*)ico.data(), ico.size()));
    }
    if (icoOk) {
        bool embedded = embedIcoFile(icoPath, launcher);
        logLine(embedded ? "[+] icon embedded into astra_launcher.exe" : "[!] icon embed failed");
    }

    // shortcut
    wchar_t desk[MAX_PATH];
    if (SUCCEEDED(SHGetFolderPathW(nullptr, CSIDL_DESKTOPDIRECTORY, nullptr, 0, desk))) {
        fs::path lnk = fs::path(desk) / L"Astra Visuals.lnk";
        if (makeShortcut(launcher, lnk, L"Astra Visuals - Minecraft 1.21.4 Fabric"))
            logLine("[+] shortcut: " + utf8(lnk.wstring()));
        else
            logLine("[!] shortcut creation failed");
    }
    SHChangeNotify(SHCNE_ASSOCCHANGED, SHCNF_IDLIST, nullptr, nullptr);
}

/* ===================== main ===================== */
static void help() {
    std::cout <<
        "astra_launcher / astra_setup - Minecraft 1.21.4 Fabric + Astra Visuals\n"
        "  --console          keep console + print log\n"
        "  --game-dir <p>     game folder (default %APPDATA%\\.minecraft)\n"
        "  --assets-all       also download sounds (.ogg)\n"
        "  --reinstall        re-download everything\n"
        "  --no-install       only launch\n"
        "  --no-launch        setup/install only\n"
        "  --profile <id>     force profile id\n"
        "  --icon-url <url>   download .ico for the launcher exe\n";
}

int main(int argc, char** argv) {
    std::string gameDir, profileArg, iconUrl;
    bool forceConsole = false, force = false, allAssets = false;
    bool noInstall = false, noLaunch = false;

    for (int i = 1; i < argc; ++i) {
        std::string a = argv[i];
        if (a == "--console") forceConsole = true;
        else if (a == "--game-dir" && i + 1 < argc) gameDir = argv[++i];
        else if (a == "--profile" && i + 1 < argc) profileArg = argv[++i];
        else if (a == "--icon-url" && i + 1 < argc) iconUrl = argv[++i];
        else if (a == "--reinstall") force = true;
        else if (a == "--assets-all") allAssets = true;
        else if (a == "--no-install") noInstall = true;
        else if (a == "--no-launch") noLaunch = true;
        else if (a == "--help" || a == "-h") { help(); return 0; }
    }

    fs::path self = selfExe();
    fs::path exeDir = self.parent_path();
    bool isSetup = lower(self.filename().string()).find("setup") != std::string::npos;

    // hide console if started by double click (only process attached)
    if (!forceConsole) {
        DWORD pids[4];
        if (GetConsoleProcessList(pids, 4) == 1) FreeConsole();
    }

    CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED);

    if (gameDir.empty()) {
        const char* ad = std::getenv("APPDATA");
        if (!ad) { logLine("[!] APPDATA not set, use --game-dir"); return 1; }
        gameDir = std::string(ad) + "\\.minecraft";
    }
    fs::path gd(gameDir);
    std::error_code ec;
    fs::create_directories(gd, ec);
    g_logFile = gd / "astra_launcher.log";

    if (isSetup) doSetup(exeDir, iconUrl, gd);

    bool needInstall = !noInstall && (force || !looksInstalled(gd));
    if (needInstall) {
        if (!doInstall(gd, exeDir, force, allAssets)) {
            logLine("[!] install failed");
            if (forceConsole) { std::cout << "Press Enter..."; std::cin.get(); }
            return 1;
        }
    } else if (!noInstall) {
        deployMod(gd, exeDir);              // на случай обновления jar
    }

    if (noLaunch) return 0;

    int rc = doLaunch(gd, profileArg, forceConsole);
    if (forceConsole) {
        std::cout << "=== exit code: " << rc << " ===\n";
    }
    CoUninitialize();
    return rc;
}