"""Bus Vision engine: simulated network, ML models, live fleet, route planner, chat parsing.

Same logic as the Colab notebook, packaged for the API.
"""
import json
import os
import re
from datetime import datetime, timedelta
from math import asin, cos, radians, sin, sqrt
from zoneinfo import ZoneInfo

import joblib
import networkx as nx
import numpy as np
import pandas as pd
from sklearn.ensemble import HistGradientBoostingRegressor

TZ = ZoneInfo("Asia/Yerevan")
SEED = 42
CAPACITY = 60
FREE_FLOW_KMH = 24
DWELL_S = 25
HEADWAY_FALLBACK_S = 600
WALK_MAX_KM, WALK_MS = 0.5, 1.33
BUSES_PER_LINE = 5
MODEL_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "models")

# ----------------------------------------------------------------------------
# Network (simulated, approximate coordinates)
# ----------------------------------------------------------------------------
STOPS = {  # id: (Armenian name, lat, lon)
    "Republic Square": ("Հանրապետության հրապարակ", 40.1776, 44.5126),
    "Opera": ("Օպերա", 40.1860, 44.5150),
    "Komitas": ("Կոմիտաս", 40.2063, 44.5130),
    "Barekamutyun": ("Բարեկամություն", 40.2056, 44.5253),
    "Marshal Baghramyan": ("Մարշալ Բաղրամյան", 40.1920, 44.5065),
    "Yeritasardakan": ("Երիտասարդական", 40.1796, 44.5222),
    "Garegin Nzhdeh Sq": ("Գարեգին Նժդեհի հրապարակ", 40.1630, 44.5130),
    "Sasuntsi Davit": ("Սասունցի Դավիթ", 40.1546, 44.5086),
    "Shengavit": ("Շենգավիթ", 40.1480, 44.4900),
    "Davtashen": ("Դավթաշեն", 40.2250, 44.4850),
    "Kanaker": ("Կանակեռ", 40.2085, 44.5360),
    "Zeytun": ("Զեյթուն", 40.1900, 44.5500),
    "Malatia": ("Մալաթիա", 40.1700, 44.4650),
    "Avan": ("Ավան", 40.2150, 44.5500),
    "Nor Nork": ("Նոր Նորք", 40.2000, 44.5700),
    "Cascade": ("Կասկադ", 40.1910, 44.5160),
    "Erebuni": ("Էրեբունի", 40.1380, 44.5350),
    "Kilikia": ("Կիլիկիա", 40.1800, 44.4900),
}
ROUTES = {
    "1": ["Avan", "Komitas", "Opera", "Republic Square", "Erebuni"],
    "3": ["Nor Nork", "Zeytun", "Komitas", "Barekamutyun"],
    "18": ["Davtashen", "Komitas", "Marshal Baghramyan", "Opera", "Republic Square", "Malatia"],
    "33": ["Zeytun", "Kanaker", "Komitas", "Cascade", "Opera"],
    "44": ["Komitas", "Barekamutyun", "Opera", "Republic Square", "Garegin Nzhdeh Sq", "Sasuntsi Davit", "Shengavit"],
    "77": ["Malatia", "Sasuntsi Davit", "Garegin Nzhdeh Sq", "Republic Square", "Yeritasardakan", "Zeytun"],
    "99": ["Davtashen", "Komitas", "Marshal Baghramyan", "Opera", "Cascade"],
}
ROUTE_COLORS = {
    "1": "#e63946",
    "3": "#457b9d",
    "18": "#2a9d8f",
    "33": "#f4a261",
    "44": "#e76f51",
    "77": "#6a4c93",
    "99": "#2b2d42"
}
LINES = {}
for _num, _stops in ROUTES.items():
    LINES[_num + ":A"] = _stops
    LINES[_num + ":B"] = _stops[::-1]
ROUTE_CODE = {num: i for i, num in enumerate(ROUTES)}
ROUTE_POP = {"1": 0.65, "3": 0.60, "18": 0.70, "33": 0.55, "44": 0.55, "77": 0.50, "99": 0.65}

ALIASES = {
    "Republic Square": ["republic", "հանրապետ"],
    "Opera": ["opera", "օպերա"],
    "Komitas": ["komitas", "կոմիտաս"],
    "Barekamutyun": ["barekamutyun", "բարեկամություն"],
    "Marshal Baghramyan": ["baghramyan", "բաղրամյան"],
    "Yeritasardakan": ["yeritasardakan", "երիտասարդական"],
    "Garegin Nzhdeh Sq": ["nzhdeh", "նժդեհ"],
    "Sasuntsi Davit": ["sasuntsi", "սասունց"],
    "Shengavit": ["shengavit", "շենգավիթ"],
    "Davtashen": ["davtashen", "դավթաշեն"],
    "Kanaker": ["kanaker", "կանակեռ"],
    "Zeytun": ["zeytun", "զեյթուն"],
    "Malatia": ["malatia", "մալաթիա"],
    "Avan": ["avan", "ավան"],
    "Nor Nork": ["nor nork", "նոր նորք"],
    "Cascade": ["cascade", "կասկադ"],
    "Erebuni": ["erebuni", "էրեբունի"],
    "Kilikia": ["kilikia", "կիլիկիա"],
}


def line_number(line):
    return line.split(":")[0]


def xy(stop):
    return (STOPS[stop][1], STOPS[stop][2])


def haversine_km(a, b):
    la1, lo1, la2, lo2 = map(radians, [a[0], a[1], b[0], b[1]])
    h = sin((la2 - la1) / 2) ** 2 + cos(la1) * cos(la2) * sin((lo2 - lo1) / 2) ** 2
    return 2 * 6371 * asin(sqrt(h))


def seg_dist(a, b):
    return haversine_km(xy(a), xy(b)) * 1.3


def pt(stop):
    return {"lat": STOPS[stop][1], "lon": STOPS[stop][2]}


# ----------------------------------------------------------------------------
# Models (trained on synthetic history, cached in ./models)
# ----------------------------------------------------------------------------
def peak_factor(hour, dow):
    p = 0.40 * np.exp(-((hour - 8.5) ** 2) / 2.0) + 0.50 * np.exp(-((hour - 18.0) ** 2) / 2.5)
    return p * (0.5 if dow >= 5 else 1.0)


def _train():
    rng = np.random.default_rng(SEED)
    seg_bias = {}
    for stops in ROUTES.values():
        for a, b in zip(stops[:-1], stops[1:]):
            seg_bias.setdefault(tuple(sorted([a, b])), rng.uniform(0.0, 0.35))

    def true_seconds(a, b, hour, dow, rain):
        pf = peak_factor(hour, dow)
        f = 1 + pf + seg_bias[tuple(sorted([a, b]))] * (0.5 + pf) + 0.12 * rain
        return (seg_dist(a, b) / FREE_FLOW_KMH * 3600 * f + DWELL_S) * rng.normal(1, 0.06)

    def true_load(num, k, n, hour, dow):
        mid = 1 - abs(k / (n - 1) - 0.5) * 0.6
        load = ROUTE_POP[num] * mid * (0.5 + 1.1 * peak_factor(hour, dow)) + 0.10
        return float(np.clip(load + rng.normal(0, 0.05), 0.02, 1.15))

    eta_rows, load_rows = [], []
    for line, stops in LINES.items():
        num = line_number(line)
        rc = ROUTE_CODE[num]
        n = len(stops)
        for dow in range(7):
            for hour in np.arange(5, 24, 0.5):
                for _ in range(2):
                    rain = int(rng.random() < 0.2)
                    for i, (a, b) in enumerate(zip(stops[:-1], stops[1:])):
                        eta_rows.append([rc, i, seg_dist(a, b), hour, dow, rain, true_seconds(a, b, hour, dow, rain)])
                    for k in range(n):
                        load_rows.append([rc, k, k / (n - 1), hour, dow, true_load(num, k, n, hour, dow)])
    eta = pd.DataFrame(eta_rows, columns=ETA_COLS + ["y"])
    load = pd.DataFrame(load_rows, columns=LOAD_COLS + ["y"])
    kw = dict(max_iter=250, learning_rate=0.08, random_state=SEED)
    return (HistGradientBoostingRegressor(**kw).fit(eta[ETA_COLS], eta["y"]),
            HistGradientBoostingRegressor(**kw).fit(load[LOAD_COLS], load["y"]))


ETA_COLS = ["route", "seg_idx", "dist_km", "hour", "dow", "rain"]
LOAD_COLS = ["route", "stop_idx", "stop_frac", "hour", "dow"]


def _load_models():
    eta_p, load_p = os.path.join(MODEL_DIR, "eta_model.joblib"), os.path.join(MODEL_DIR, "occupancy_model.joblib")
    if os.path.exists(eta_p) and os.path.exists(load_p):
        return joblib.load(eta_p), joblib.load(load_p)
    eta_m, load_m = _train()
    os.makedirs(MODEL_DIR, exist_ok=True)
    joblib.dump(eta_m, eta_p)
    joblib.dump(load_m, load_p)
    return eta_m, load_m


eta_model, load_model = _load_models()


def predict_segments(line, when, rain=0):
    stops = LINES[line]
    rc = ROUTE_CODE[line_number(line)]
    h, dow = when.hour + when.minute / 60, when.weekday()
    X = pd.DataFrame([[rc, i, seg_dist(a, b), h, dow, rain] for i, (a, b) in enumerate(zip(stops[:-1], stops[1:]))],
                     columns=ETA_COLS)
    return eta_model.predict(X)


def predict_loads(line, when):
    stops = LINES[line]
    rc = ROUTE_CODE[line_number(line)]
    n = len(stops)
    h, dow = when.hour + when.minute / 60, when.weekday()
    X = pd.DataFrame([[rc, k, k / (n - 1), h, dow] for k in range(n)], columns=LOAD_COLS)
    return np.clip(load_model.predict(X), 0.02, 1.15)


# ----------------------------------------------------------------------------
# Live fleet (simulated; buses loop along their line using the real clock)
# ----------------------------------------------------------------------------
_rb = np.random.default_rng(7)
_BUS_PARAMS = {(line, b): ((b + _rb.uniform(-0.25, 0.25)) / BUSES_PER_LINE, _rb.normal(0, 0.07))
               for line in LINES for b in range(BUSES_PER_LINE)}


def now_local(sim_time=None):
    n = datetime.now(TZ)
    if sim_time:
        try:
            parts = sim_time.strip().split(":")
            h, m = int(parts[0]), int(parts[1])
            if 0 <= h < 24 and 0 <= m < 60:
                n = n.replace(hour=h, minute=m)
        except Exception:
            pass
    return n.replace(tzinfo=None)


def build_live_state(when):
    secs_of_day = when.hour * 3600 + when.minute * 60 + when.second
    st = {"when": when, "seg_t": {}, "ratio": {}, "load": {}, "buses": []}
    for line, stops in LINES.items():
        seg = predict_segments(line, when)
        free = np.array([seg_dist(a, b) / FREE_FLOW_KMH * 3600 + DWELL_S for a, b in zip(stops[:-1], stops[1:])])
        loads = predict_loads(line, when)
        st["seg_t"][line], st["ratio"][line], st["load"][line] = seg, seg / free, loads
        cycle = float(seg.sum())
        for b in range(BUSES_PER_LINE):
            phase, noise = _BUS_PARAMS[(line, b)]
            frac = (phase + (secs_of_day % cycle) / cycle) % 1.0
            pos = min(frac * (len(stops) - 1), len(stops) - 1.001)
            i, f = int(pos), pos - int(pos)
            (la1, lo1), (la2, lo2) = xy(stops[i]), xy(stops[i + 1])
            load = float(np.clip(loads[int(np.ceil(pos))] + noise, 0.02, 1.15))
            st["buses"].append(dict(id=f"{line_number(line)}-{line[-1]}{b + 1}", line=line, number=line_number(line),
                                    pos=pos, lat=la1 + (la2 - la1) * f, lon=lo1 + (lo2 - lo1) * f,
                                    next_stop=stops[i + 1], load=load, free=int(round(CAPACITY * (1 - load)))))
    return st


# ----------------------------------------------------------------------------
# Route planner
# ----------------------------------------------------------------------------
def next_bus(state, line, k):
    seg = state["seg_t"][line]
    best = (HEADWAY_FALLBACK_S, None)
    for b in state["buses"]:
        if b["line"] != line or b["pos"] > k:
            continue
        cur = int(b["pos"])
        frac = b["pos"] - cur
        t = 0.0 if cur >= k else (1 - frac) * seg[cur] + seg[cur + 1:k].sum()
        if t < best[0] or best[1] is None:
            best = (float(t), b)
    return best


def build_graph(state):
    G = nx.DiGraph()
    for line, stops in LINES.items():
        seg, loads, ratio = state["seg_t"][line], state["load"][line], state["ratio"][line]
        for k, s in enumerate(stops):
            node = ("L", s, line)
            wait, bus = next_bus(state, line, k)
            G.add_edge(("S", s), node, kind="board", time=wait, line=line, bus=bus,
                       crowd=bus["load"] if bus else float(loads[k]), ratio=1.0)
            G.add_edge(node, ("S", s), kind="alight", time=0.0, line=line, crowd=0.0, ratio=1.0)
            if k < len(stops) - 1:
                G.add_edge(node, ("L", stops[k + 1], line), kind="ride", time=float(seg[k]), line=line,
                           crowd=float(loads[k + 1]), ratio=float(ratio[k]))
    names = list(STOPS)
    for i, a in enumerate(names):
        for b in names[i + 1:]:
            d = haversine_km(xy(a), xy(b)) * 1.2
            if d <= WALK_MAX_KM:
                for u, v in ((a, b), (b, a)):
                    G.add_edge(("S", u), ("S", v), kind="walk", time=d * 1000 / WALK_MS, line=None, crowd=0.0, ratio=1.0)
    return G


PROFILES = {
    "Fastest": dict(crowd_w=0.0, board_pen=30, hy="Ամենաարագ"),
    "Comfortable": dict(crowd_w=1.6, board_pen=120, hy="Ամենահարմարավետ"),
    "Balanced": dict(crowd_w=0.6, board_pen=75, hy="Հավասարակշռված"),
    "Alternative": dict(crowd_w=0.6, board_pen=75, hy="Այլընտրանքային"),
}


def _crowd_pen(load):
    return max(0.0, load - 0.6) / 0.4


def _weight(profile, banned=()):
    def w(u, v, d):
        if d["kind"] in ("board", "ride") and line_number(d["line"]) in banned:
            return None
        if d["kind"] == "board":
            return d["time"] + profile["board_pen"]
        if d["kind"] == "ride":
            return d["time"] * (1 + profile["crowd_w"] * _crowd_pen(d["crowd"]))
        return d["time"]
    return w


def _path_to_option(G, path, name):
    legs, cur = [], None
    for u, v in zip(path[:-1], path[1:]):
        d = G[u][v]
        if d["kind"] == "walk":
            legs.append(dict(type="walk", frm=u[1], to=v[1], secs=d["time"]))
        elif d["kind"] == "board":
            cur = dict(type="bus", line=d["line"], number=line_number(d["line"]), frm=u[1], to=u[1], wait=d["time"],
                       ride=0.0, segs=[], loads=[], ratios=[], bus=d["bus"])
        elif d["kind"] == "ride":
            cur["to"] = v[1]
            cur["ride"] += d["time"]
            cur["segs"].append((v[1], d["time"]))
            cur["loads"].append(d["crowd"])
            cur["ratios"].append(d["ratio"])
        elif d["kind"] == "alight":
            legs.append(cur)
            cur = None
    bus_legs = [l for l in legs if l["type"] == "bus"]
    total = sum(l["secs"] for l in legs if l["type"] == "walk") + sum(l["wait"] + l["ride"] for l in bus_legs)
    return dict(
        name=name, legs=legs, total_s=total, transfers=max(0, len(bus_legs) - 1),
        free_seats=float(np.mean([CAPACITY * (1 - np.mean(l["loads"])) for l in bus_legs])) if bus_legs else CAPACITY,
        traffic=float(np.mean([r for l in bus_legs for r in l["ratios"]])) if bus_legs else 1.0)


def plan(state, origin, dest, max_options=3):
    G = build_graph(state)
    src, dst = ("S", origin), ("S", dest)

    def route(profile, banned=()):
        try:
            return nx.shortest_path(G, src, dst, weight=_weight(PROFILES[profile], banned))
        except (nx.NetworkXNoPath, nx.NodeNotFound):
            return None

    options, seen = [], set()

    def add(name, path):
        if not path:
            return
        opt = _path_to_option(G, path, name)
        key = tuple((l["type"], l.get("line"), l["frm"], l["to"]) for l in opt["legs"])
        if key not in seen:
            seen.add(key)
            options.append(opt)

    for name in ("Fastest", "Comfortable", "Balanced"):
        add(name, route(name))
    if options and len(options) < max_options:
        for l in [l for l in options[0]["legs"] if l["type"] == "bus"]:
            add("Alternative", route("Balanced", banned=(l["number"],)))
    options.sort(key=lambda o: o["total_s"])
    return options[:max_options]


# ----------------------------------------------------------------------------
# Presentation helpers (JSON for the app, text for the chat)
# ----------------------------------------------------------------------------
def mins(s):
    return max(1, round(s / 60))


def traffic_label(r, lang="en"):
    k = 0 if r < 1.15 else (1 if r < 1.4 else 2)
    return (["light traffic", "moderate traffic", "heavy traffic"] if lang == "en"
            else ["թեթև երթևեկություն", "չափավոր խցանում", "ծանր խցանում"])[k]


def sname(s, lang="en"):
    return s if lang == "en" else STOPS[s][0]


def notifications(opt):
    out, el = [], 0.0

    def add(title, text, title_hy, text_hy):
        out.append(dict(offset_s=round(el, 1), title=title, text=text, title_hy=title_hy, text_hy=text_hy))

    for l in opt["legs"]:
        if l["type"] == "walk":
            add("Walk", f"Walk to {l['to']} ({mins(l['secs'])} min)", "Քայլեք", f"Քայլեք մինչև «{sname(l['to'], 'hy')}» ({mins(l['secs'])} րոպե)")
            el += l["secs"]
            continue
        n = l["number"]
        add(f"Go to {l['frm']}", f"Bus {n} arrives in ~{mins(l['wait'])} min",
            f"Գնացեք «{sname(l['frm'], 'hy')}»", f"{n} համարի ավտոբուսը կժամանի ~{mins(l['wait'])} րոպեից")
        el += l["wait"]
        free = l["bus"]["free"] if l["bus"] else int(CAPACITY * (1 - np.mean(l["loads"])))
        add(f"Bus {n} is here", f"{free} free places. Board now!",
            f"{n} համարի ավտոբուսը կանգառում է", f"{free} ազատ տեղ։ Նստեք հիմա։")
        for j, (stop, secs) in enumerate(l["segs"]):
            if j == len(l["segs"]) - 1:
                add("Next stop: get off", f"Get ready to get off at {stop}",
                    "Հաջորդ կանգառում իջեք", f"Պատրաստվեք իջնել «{sname(stop, 'hy')}»")
            el += secs
        add("Get off now", f"Get off at {l['to']}", "Իջեք հիմա", f"Իջեք «{sname(l['to'], 'hy')}» կանգառում")
    add("Arrived", f"You arrived. Total trip {mins(el)} min", "Հասաք", f"Ճանապարհորդությունը ավարտվեց՝ {mins(el)} րոպե")
    return out


def option_to_json(opt):
    legs = []
    for l in opt["legs"]:
        if l["type"] == "walk":
            legs.append(dict(type="walk", number=None, from_stop=l["frm"], to_stop=l["to"],
                             from_hy=STOPS[l["frm"]][0], to_hy=STOPS[l["to"]][0], wait_min=0,
                             ride_min=mins(l["secs"]), free_places=None, path=[pt(l["frm"]), pt(l["to"])]))
        else:
            stops = LINES[l["line"]]
            i = stops.index(l["frm"])
            free = l["bus"]["free"] if l["bus"] else int(CAPACITY * (1 - np.mean(l["loads"])))
            legs.append(dict(type="bus", number=l["number"], from_stop=l["frm"], to_stop=l["to"],
                             from_hy=STOPS[l["frm"]][0], to_hy=STOPS[l["to"]][0], wait_min=mins(l["wait"]),
                             ride_min=mins(l["ride"]), free_places=free,
                             path=[pt(s) for s in stops[i:i + len(l["segs"]) + 1]]))
    return dict(name=opt["name"], name_hy=PROFILES[opt["name"]]["hy"], total_min=mins(opt["total_s"]),
                transfers=opt["transfers"], free_seats=int(round(opt["free_seats"])),
                traffic_ratio=round(opt["traffic"], 2), traffic_label=traffic_label(opt["traffic"], "en"),
                traffic_label_hy=traffic_label(opt["traffic"], "hy"), legs=legs, notifications=notifications(opt))


def describe_option(i, o, lang):
    label = o["name"] if lang == "en" else PROFILES[o["name"]]["hy"]
    if lang == "en":
        head = (f"Option {i} – {label}: {mins(o['total_s'])} min · {o['transfers']} transfer(s) · "
                f"~{o['free_seats']:.0f} free places · {traffic_label(o['traffic'], lang)}")
    else:
        head = (f"Տարբերակ {i} – {label}՝ {mins(o['total_s'])} րոպե · {o['transfers']} տեղափոխություն · "
                f"~{o['free_seats']:.0f} ազատ տեղ · {traffic_label(o['traffic'], lang)}")
    lines = [head]
    for l in o["legs"]:
        if l["type"] == "walk":
            lines.append(f"  🚶 {'Walk' if lang == 'en' else 'Քայլեք'} {sname(l['frm'], lang)} → {sname(l['to'], lang)} "
                         f"({mins(l['secs'])} {'min' if lang == 'en' else 'րոպե'})")
        elif lang == "en":
            lines.append(f"  🚌 Bus {l['number']}: board at {l['frm']}, get off at {l['to']} "
                         f"(wait ~{mins(l['wait'])} min, ride {mins(l['ride'])} min)")
        else:
            lines.append(f"  🚌 {l['number']} համարի ավտոբուս՝ նստեք «{sname(l['frm'], lang)}», իջեք «{sname(l['to'], lang)}» "
                         f"(սպասում՝ ~{mins(l['wait'])} րոպե, ճանապարհ՝ {mins(l['ride'])} րոպե)")
    return "\n".join(lines)


# ----------------------------------------------------------------------------
# Chat: stop extraction (rule-based, optional Claude) + answer
# ----------------------------------------------------------------------------
def rule_parse(text):
    t = text.lower()
    found = []
    for sid, al in ALIASES.items():
        for a in al:
            i = t.find(a)
            if i >= 0:
                found.append((i, sid, a))
                break
    found.sort()
    if len(found) < 2:
        return None

    def is_origin(i, a):
        tail = re.split(r"\s", t[i + len(a): i + len(a) + 14])[0]
        return "ից" in tail or "from" in t[max(0, i - 10): i]

    origin = next((s for i, s, a in found if is_origin(i, a)), found[0][1])
    dest = next((s for i, s, a in found if s != origin), None)
    return (origin, dest) if dest else None


def llm_call(prompt, max_tokens=700):
    key = os.environ.get("ANTHROPIC_API_KEY")
    if not key:
        return None
    try:
        import anthropic
        msg = anthropic.Anthropic(api_key=key).messages.create(
            model=os.environ.get("CLAUDE_MODEL", "claude-3-5-sonnet-latest"), max_tokens=max_tokens,
            messages=[{"role": "user", "content": prompt}])
        return msg.content[0].text
    except Exception:
        return None


def llm_parse(text):
    out = llm_call("Extract the start and end stops from this public-transport request (any language). Valid stop names: "
                   + ", ".join(STOPS) + '.\nReply with JSON only, e.g. {"origin": "Opera", "destination": "Zeytun"}, '
                   'or {"origin": null, "destination": null} if unclear.\nRequest: ' + text, max_tokens=100)
    if not out:
        return None
    try:
        j = json.loads(re.search(r"\{.*\}", out, re.S).group(0))
        if j["origin"] in STOPS and j["destination"] in STOPS and j["origin"] != j["destination"]:
            return j["origin"], j["destination"]
    except Exception:
        pass
    return None


def chat(text, when):
    lang = "hy" if re.search(r"[԰-֏]", text) else "en"
    parsed = llm_parse(text) or rule_parse(text)
    if not parsed:
        reply = ("I couldn't find two stops in your message. Known stops: " + ", ".join(STOPS)) if lang == "en" else \
                ("Չհասկացա սկզբնակետն ու նպատակակետը։ Հասանելի կանգառներ՝ " + ", ".join(v[0] for v in STOPS.values()))
        return dict(reply=reply, origin=None, destination=None, options=[])
    origin, dest = parsed
    state = build_live_state(when)
    options = plan(state, origin, dest)
    if not options:
        return dict(reply="No route found." if lang == "en" else "Երթուղի չգտնվեց։", origin=origin, destination=dest, options=[])
    intro = (f"Routes from {origin} to {dest} (now {when:%H:%M}):" if lang == "en"
             else f"Երթուղիներ «{sname(origin, lang)}» → «{sname(dest, lang)}» ({when:%H:%M}).")
    body = "\n".join(describe_option(i, o, lang) for i, o in enumerate(options, 1))
    polished = llm_call("You are Bus Vision's assistant. Rewrite this route summary as a short, friendly answer in the same "
                        "language as the user's request. Keep every number and bus number exactly as given and recommend one "
                        f"option.\nUser request: {text}\n\n{intro}\n{body}")
    return dict(reply=polished or f"{intro}\n{body}", origin=origin, destination=dest,
                options=[option_to_json(o) for o in options])
