# Sonda temporária: como o YouTube entrega as lives para o cliente VISIONOS (playlist HLS, pedaços, durações)
import json, re, time, urllib.request, urllib.error, sys

UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
out = []
def log(*a):
    s = " ".join(str(x) for x in a); print(s); out.append(s)

def get(url, headers=None, rng=None):
    h = {"User-Agent": UA}; h.update(headers or {})
    if rng: h["Range"] = rng
    t = time.time()
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=h), timeout=30) as r:
            b = r.read(); return r.status, dict(r.headers), b, time.time() - t
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers), b"", time.time() - t

def post(url, body, headers):
    r = urllib.request.Request(url, json.dumps(body).encode(), {"Content-Type": "application/json", **headers})
    return json.load(urllib.request.urlopen(r, timeout=30))

def search_live(q):
    body = {"context": {"client": {"clientName": "WEB", "clientVersion": "2.20251120.01.00", "hl": "pt", "gl": "BR"}}, "query": q, "params": "EgJAAQ%3D%3D"}
    d = post("https://www.youtube.com/youtubei/v1/search?prettyPrint=false", body, {"User-Agent": UA})
    return list(dict.fromkeys(re.findall(r'"videoId": ?"([\w-]{11})"', json.dumps(d))))

CLIENTS = [
    ("VISIONOS", "1.02", 101, UA, {"deviceMake": "Apple", "deviceModel": "RealityDevice17,1", "osName": "visionOS", "osVersion": "26.5.23O471"}),
    ("IOS", "20.10.4", 5, "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)", {"deviceMake": "Apple", "deviceModel": "iPhone16,2", "osName": "iPhone", "osVersion": "18.3.2.22D82"}),
    ("WEB_SAFARI", "2.20251120.01.00", 1, UA, {}),
    ("MWEB", "2.20251120.01.00", 2, "Mozilla/5.0 (iPhone; CPU iPhone OS 18_3 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.3 Mobile/15E148 Safari/604.1", {}),
]
def player(vid):
    for name, ver, num, ua, extra in CLIENTS:
        body = {"context": {"client": {"clientName": name, "clientVersion": ver, "hl": "pt", "gl": "BR", **extra}}, "videoId": vid, "contentCheckOk": True, "racyCheckOk": True}
        try:
            d = post("https://www.youtube.com/youtubei/v1/player?prettyPrint=false", body, {"User-Agent": ua, "X-YouTube-Client-Name": str(num), "X-YouTube-Client-Version": ver})
        except Exception as e:
            log(vid, name, "falhou", e); continue
        ps = d.get("playabilityStatus", {})
        log(vid, name, ps.get("status"), ps.get("reason"), "hls" if d.get("streamingData", {}).get("hlsManifestUrl") else "")
        if d.get("streamingData", {}).get("hlsManifestUrl"): return d
    return d

def short(u): return re.sub(r"https://[^ ]*?/(sq/\d+)/.*", r"<url \1>", u) if u.startswith("http") else u

def media(name, url):
    st, h, b, dt = get(url)
    txt = b.decode("utf-8", "replace")
    lines = txt.splitlines()
    log(f"  -- {name}: HTTP {st} em {dt:.2f}s, {len(lines)} linhas")
    for l in lines[:14]: log("     " + short(l)[:220])
    durs = [float(l[8:].split(",")[0]) for l in lines if l.startswith("#EXTINF:")]
    urls = [l for l in lines if l.startswith("http")]
    seq = next((l for l in lines if l.startswith("#EXT-X-MEDIA-SEQUENCE")), None)
    log(f"     segmentos={len(durs)} durações distintas={sorted(set(durs))[:8]} pdt={sum(l.startswith('#EXT-X-PROGRAM-DATE-TIME') for l in lines)} {seq}")
    log("     tags:", sorted(set(l.split(':')[0] for l in lines if l.startswith('#'))))
    if urls:
        sq = re.search(r"/sq/(\d+)/", urls[0]); log("     primeiro sq na URL:", sq and sq.group(1))
        st2, h2, b2, dt2 = get(urls[-1])
        log(f"     último pedaço: HTTP {st2} {len(b2)} bytes em {dt2:.2f}s tipo={h2.get('Content-Type')}")
        if b2[:4]: log("     começo:", b2[:12].hex())
        if sq:
            n = int(sq.group(1)) - 300
            st3, _, b3, dt3 = get(re.sub(r"/sq/\d+/", f"/sq/{n}/", urls[0]))
            log(f"     pedaço 300 antes (DVR): HTTP {st3} {len(b3)} bytes em {dt3:.2f}s")
    # o ritmo de atualização
    last = None
    for i in range(5):
        st, _, b, dt = get(url)
        l = b.decode("utf-8", "replace").splitlines()
        s = next((x for x in l if x.startswith("#EXT-X-MEDIA-SEQUENCE")), "")
        log(f"     t+{i*2.5:.1f}s: HTTP {st} {dt:.2f}s {s} segs={sum(x.startswith('#EXTINF') for x in l)}")
        time.sleep(2.5)
    return txt

ids = []
for q in ["futebol ao vivo", "ao vivo agora", "live news"]:
    try: ids += search_live(q)[:3]
    except Exception as e: log("busca falhou", q, e)
ids = list(dict.fromkeys(ids + ["jfKfPfyJRdk"]))[:6]
log("vídeos:", ids)
for vid in ids:
    try:
        d = player(vid)
    except Exception as e:
        log(vid, "player falhou", e); continue
    vd = d.get("videoDetails", {}); sd = d.get("streamingData", {})
    log(f"\n== {vid} {vd.get('title','')[:60]!r} status={d.get('playabilityStatus',{}).get('status')} isLive={vd.get('isLive')} latency={vd.get('latencyClass')} isLowLatency={vd.get('isLowLatencyLiveStream')}")
    log("   adaptive:", [(f.get('itag'), f.get('mimeType','')[:40], f.get('height')) for f in sd.get('adaptiveFormats', [])][:12])
    log("   dash:", bool(sd.get('dashManifestUrl')))
    hls = sd.get("hlsManifestUrl")
    if not hls or not vd.get("isLive"): continue
    st, h, b, dt = get(hls)
    m = b.decode("utf-8", "replace")
    log(f"  master: HTTP {st} em {dt:.2f}s")
    for l in m.splitlines(): log("   " + (l if not l.startswith("http") else "<url " + "/".join(re.findall(r"/(itag/\d+)", l)) + ">")[:260])
    variants = [l for l in m.splitlines() if l.startswith("http")]
    uris = re.findall(r'URI="([^"]+)"', m)
    if variants: media("variante mais alta", variants[-1])
    if len(variants) > 1: media("variante mais baixa", variants[0])
    for u in uris[:1]: media("áudio separado", u)
open("tools/probe/result.txt", "w").write("\n".join(out))
