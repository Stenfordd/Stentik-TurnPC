"""Zjednodušený model očekávaného DPS pro RoR2 Command buildy.
Čísla itemů jsou z wikitextu (ror2-wiki-dump2.json), viz komentáře. Model je záměrně jednoduchý a vždy uvádí své předpoklady.
Jednotka damage: 1.0 = 100 % základního damage postavy (D). Výstup je relativní DPS, ne absolutní čísla ve hře."""
import math, copy

# ---- scénáře: cílů v dosahu, zabití za sekundu, podíl plného HP na cílech (Crowbar), bossová flaga
SCEN = {
    "boss":  dict(E=1,  kills=0.0, full=0.10, boss=1, w=0.5),
    "crowd": dict(E=10, kills=1.5, full=0.30, boss=0, w=0.5),
}

# ---- parametry survivorů (zdroj: wiki stránky postav; h0 = zásahů/s při AS 1, p = proc koef., d = dmg zásahu v D)
SURV = {
    "commando": dict(
        # Double Tap: 100 %, proc 1,0, ~6 střel/s (wiki Commando)
        prim=dict(h0=6.0, p=1.0, d=1.0, crit_arrows=False),
        # skilly: (damage v D, cooldown s, proc, cíle navíc v crowdu) - Frag Grenade 700 % (wiki), Phase Round 300 %
        skills=[dict(d=7.0, cd=5.0, p=1.0, name="Frag Grenade"), dict(d=3.0, cd=3.0, p=1.0, name="Phase Round")],
        crit0=0.01, focus=0.8),
    "huntress_strafe": dict(
        # Strafe: 150 %, proc 1,0, jeden šíp za 0,5 s při AS 1 (wiki Huntress)
        prim=dict(h0=2.0, p=1.0, d=1.5, crit_arrows=False),
        skills=[dict(d=27.0, cd=12.0, p=1.0, name="Ballista"), dict(d=2.5, cd=7.0, p=1.0, name="Laser Glaive")],
        crit0=0.01, focus=0.5),
    "huntress": dict(
        # Flurry: 3 šípy po 100 %, proc 0,7, cyklus 1,3 s; při critu 6 šípů (wiki Huntress)
        prim=dict(h0=3 / 1.3, p=0.7, d=1.0, crit_arrows=True),
        # Ballista 3×900 % / 12 s, Laser Glaive 250 % / 7 s
        skills=[dict(d=27.0, cd=12.0, p=1.0, name="Ballista"), dict(d=2.5, cd=7.0, p=1.0, name="Laser Glaive")],
        crit0=0.01, focus=0.5),
    "engineer_laser": dict(
        # Laser Cutter: 9 zásahů/s při AS 1, proc 0,7; damage na zásah 30 % (1,2 s) -> 50 % (1,2 s) -> 70 % (držíš dál) (wiki Engineer).
        # Předpoklad: laser držím ~6 s v kuse => průměr (1,2*0,3 + 1,2*0,5 + 3,6*0,7) / 6 = 0,58 (můj odhad).
        prim=dict(h0=9.0, p=0.7, d=0.58, crit_arrows=False),
        skills=[],     # miny a harpuny: wiki u nich neuvádí damage, proto nemodeluji
        # 2 turrety TR12 Gauss, dědí všechny itemy (i attack speed): 0,70 damage na výstřel, 1 výstřel / 0,35 s, proc 1,0 (wiki); předpoklad: oba turrety stojí pořád
        streams=[dict(h0=2 / 0.35, p=1.0, d=0.70, name="Engineer Turret")],
        crit0=0.01, focus=0.5),
    "bandit_burst": dict(
        # Burst: 5 broků po 100 %, proc 0,5 každý; frekvence palby (1 salva/s při AS 1) je můj odhad
        prim=dict(h0=5.0, p=0.5, d=1.0, crit_arrows=False),
        skills=[dict(d=9.0, cd=4.0, p=1.0, name="Lights Out"), dict(d=3.6, cd=4.0, p=1.0, name="Serrated Dagger")],
        crit0=0.01, focus=0.9),
    "bandit": dict(
        # Blast 330 %, proc 1,0 (wiki); frekvence palby je můj odhad (1,5/s při AS 1)
        prim=dict(h0=1.5, p=1.0, d=3.3, crit_arrows=False),
        # Lights Out 600 % × (1..3 podle ztraceného HP, ~1,5), cd 4 s
        skills=[dict(d=9.0, cd=4.0, p=1.0, name="Lights Out"), dict(d=3.6, cd=4.0, p=1.0, name="Serrated Dagger")],
        crit0=0.01, focus=0.9),
}

ATG_P = 0.02     # efektivní řetězení po zásahu rakety AtG. Wiki říká proc 1,0, ale v obou itemově těžkých runech (Commando 25 AtG, Engineer 11 AtG)
                 # vychází jen ~2 % (Ukulele/Hook/Perforators mají průměrný zásah řádově menší než raketa); fit viz calib2.py

def n(inv, k): return inv.get(k, 0)

def stats(inv, S):
    """AS, crit chance, crit mult, dmg mult (bez situačních)"""
    irr = n(inv, "Irradiant Pearl")
    C = S["crit0"] + 0.10 * n(inv, "Lens-Maker's Glasses") + (0.05 if n(inv, "Harvester's Scythe") else 0) \
        + (0.05 if n(inv, "Predatory Instincts") else 0) + 0.10 * irr
    C = min(1.0, C)
    m = 2.0 + 1.0 * n(inv, "Laser Scope")           # Laser Scope: +100 % crit dmg bonus za kus (wiki), základ crit = ×2
    pi = n(inv, "Predatory Instincts")
    pi_as = 0.12 * (3 + 2 * (pi - 1)) * C if pi else 0.0   # buff plný při 100 % critu (wiki: 12 %/stack, 3 (+2/stack) stacků)
    A = 1 + 0.15 * n(inv, "Soldier's Syringe") + 0.075 * n(inv, "Mocha") + pi_as + 0.10 * irr
    return A, C, m

def ec(C, m): return 1 + C * (m - 1)       # očekávaný crit faktor

def cdr_factor(inv): return max(0.75 ** n(inv, "Alien Head"), 0.0)

class Ctx:
    def __init__(self, inv, scen, S):
        self.inv, self.sc, self.S = inv, SCEN[scen], S
        self.A, self.C, self.m = stats(inv, S)
        bl = n(inv, "Bolstering Lantern")
        if bl and self.sc["E"] > 1:      # wiki: 10 % (+3,5 %/kus) AS za každého nepřítele/spojence v 20 m, max 3 (+1/kus) stacků
            self.A += min(3 + (bl - 1), self.sc["E"]) * (0.10 + 0.035 * (bl - 1))
        self.EC = ec(self.C, self.m)
        # situační přímý multiplikátor (Crowbar, Focus Crystal, AP Rounds, Delicate Watch)
        sc = self.sc
        crow = 1 + 0.75 * n(inv, "Crowbar") * sc["full"]
        focus = 1 + 0.20 * n(inv, "Focus Crystal") * S["focus"]
        ap = 1 + 0.20 * n(inv, "Armor-Piercing Rounds") * sc["boss"]
        dw = 1 + 0.20 * n(inv, "Delicate Watch")
        irr = 1 + 0.10 * n(inv, "Irradiant Pearl")
        # Chronic Expansion: +3,5 % (+1 % za kus) za stack buffu, max 10 (+5 za kus) stacků, 7 s po zabití (wiki) -> jen když se zabíjí
        ce = n(inv, "Chronic Expansion")
        if ce and sc["kills"] > 0:
            stk = min(10 + 5 * (ce - 1), sc["kills"] * 7.0)
            ce_m = 1 + stk * (0.035 + 0.01 * (ce - 1))
        else: ce_m = 1.0
        sg = 1 + n(inv, "Shaped Glass")          # +100 % základního damage za kus (wiki), cena: HP / (1 + kusů)
        self.dmult = crow * focus * ap * dw * irr * ce_m * sg
        # ICBM
        i = n(inv, "Pocket I.C.B.M.")
        self.missiles = 3 if i else 1
        self.icbm_dmg = 1 + 0.5 * max(0, i - 1)

def hit(ctx, dmg, p, mask=frozenset(), can_crit=True, src="prim", wt=1.0, acc=None):
    """Očekávaný damage jednoho zásahu včetně řetězených procs; připisuje damage zdroji (src), který zásah zasadil
    (stejně jako Run log ve hře). Stejný item se v jednom řetězci neopakuje."""
    inv, sc = ctx.inv, ctx.sc
    def add(s_, v): acc[s_] = acc.get(s_, 0.0) + wt * v
    add(src, dmg * (ctx.EC if can_crit else 1.0))
    if p <= 0: return
    E = sc["E"]
    k = n(inv, "AtG Missile Mk. 1")
    if k and "atg" not in mask:
        hit(ctx, 3.0 * k * ctx.icbm_dmg * dmg, ATG_P, mask | {"atg"}, True, "AtG Missile Mk. 1", wt * min(1.0, 0.10 * p) * ctx.missiles, acc)
    k = n(inv, "Charged Perforator")
    if k and "cp" not in mask:
        hit(ctx, 5.0 * k * dmg, 1.0, mask | {"cp"}, True, "Charged Perforator", wt * min(1.0, 0.10 * p), acc)
    k = n(inv, "Ukulele")
    if k and "uku" not in mask:
        T = min(3 + 2 * (k - 1), max(0, E - 1))
        if T > 0: hit(ctx, 0.8 * dmg, 0.2, mask | {"uku"}, True, "Ukulele", wt * min(1.0, 0.25 * p) * T, acc)
    k = n(inv, "Brilliant Behemoth")
    if k and "beh" not in mask and "atg" not in mask:   # Run log: exploduje na primary i na bolty Ukulele, ale ne na zásahy raket AtG (run 2: 3,29M = 0,6 x 745 bolt x 7,2k)
        r = (4 + 2.5 * (k - 1)) * p
        Tb = 1 + (E - 1) * min(1.0, (r / 12.0) ** 2)
        add("Brilliant Behemoth", Tb * 0.6 * dmg * ctx.EC)
    k = n(inv, "Sentient Meat Hook")
    if k and "hook" not in mask:
        T = min(10 + 5 * (k - 1), max(0, E - 1))
        if T > 0: hit(ctx, 1.0 * dmg, 0.33, mask | {"hook"}, True, "Sentient Meat Hook", wt * min(1.0, 0.20 * k * p) * T, acc)
    k = n(inv, "Electric Boomerang")
    if k and "boom" not in mask:
        hit(ctx, 1.2 * k * dmg, 1.0, mask | {"boom"}, True, "Electric Boomerang", wt * min(1.0, 0.15 * p) * 2, acc)   # 15 %, 120 %/kus, tam i zpět
    k = n(inv, "Molten Perforator")
    if k and "mp" not in mask:
        T = 1 if sc["boss"] else 2                       # 3 kuličky, na bossovi zasáhnou všechny, v davu 2 cíle (odhad)
        hit(ctx, 3.0 * k * dmg, 0.7, mask | {"mp"}, True, "Molten Perforator", wt * min(1.0, 0.10 * p) * 3 * T, acc)
        add("Molten Perforator", min(1.0, 0.10 * p) * 3 * T * 1.5 * k * dmg)      # burn +150 %/kus
    k = n(inv, "Polylute")
    if k and "poly" not in mask:
        hit(ctx, 0.6 * dmg, 0.2, mask | {"poly"}, True, "Polylute", wt * min(1.0, 0.25 * p) * 3 * k, acc)
    k = n(inv, "Plasma Shrimp")
    if k and "shrimp" not in mask:
        hit(ctx, 0.4 * k * ctx.icbm_dmg * dmg, 0.2, mask | {"shrimp"}, True, "Plasma Shrimp", wt * min(1.0, p) * 0.5 * ctx.missiles, acc)   # 50 % času máš štít (předpoklad)
    k = n(inv, "Shatterspleen")
    if k: add("Shatterspleen", min(1.0, ctx.C * p) * 2.4)     # bleed z critu: 240 % ZÁKLADNÍHO damage (jako Tri-Tip), ne total damage zásahu
    k = n(inv, "Sticky Bomb")
    if k: add("Sticky Bomb", min(1.0, 0.05 * k * p) * 1.8 * dmg * min(E, 3))
    k = n(inv, "Tri-Tip Dagger")
    if k: add("Tri-Tip Dagger", min(1.0, 0.10 * k * p) * 2.4)      # 240 % základního damage; Run log: bleed 0,1 % (model s total damage ho nadhodnocoval 50x)

def dps_acc(inv, scen, S):
    ctx = Ctx(inv, scen, S); sc = ctx.sc; acc = {}
    pr = S["prim"]
    h = pr["h0"] * ctx.A * ((1 + ctx.C) if pr["crit_arrows"] else 1.0)
    hit(ctx, pr["d"] * ctx.dmult, pr["p"], frozenset(), True, "Primary", h, acc)
    for st in S.get("streams", []):     # trvalé zdroje zásahů navíc (např. turrety Engineera, které dědí itemy)
        hit(ctx, st["d"] * ctx.dmult, st["p"], frozenset(), True, st["name"], st["h0"] * ctx.A, acc)
    cdr = cdr_factor(inv)
    for sk in S["skills"]:
        cd = max(1.0, sk["cd"] * cdr)      # efektivní minimum 1 s (animace/cast), ne 0,5 s z wiki: můj předpoklad
        hit(ctx, sk["d"] * ctx.dmult, sk["p"], frozenset(), True, "Skills", 1.0 / cd, acc)
    rb, kb = n(inv, "Runald's Band"), n(inv, "Kjaro's Band")
    bigs = [sk for sk in S["skills"] if sk["d"] >= 4.0]
    if bigs:
        bd = max(sk["d"] for sk in bigs) * ctx.dmult
        if rb: acc["Runald's Band"] = acc.get("Runald's Band", 0) + 0.1 * 2.5 * rb * bd * ctx.EC
        if kb: acc["Kjaro's Band"] = acc.get("Kjaro's Band", 0) + 0.1 * 3.0 * kb * bd * ctx.EC
    k = sc["kills"]
    if k:
        t = n(inv, "Ceremonial Dagger")
        if t: acc["Ceremonial Dagger"] = k * 3 * 1.5 * t * ctx.EC * 0.8
        w = n(inv, "Will-o'-the-wisp")
        if w: hit(ctx, 3.5 + 2.8 * (w - 1), 1.0, frozenset({"wisp"}), True, "Will-o'-the-wisp", k * min(sc["E"], 3), acc)
        g = n(inv, "Gasoline")
        if g: acc["Gasoline"] = k * (1.5 + 0.75 * (g - 1)) * min(sc["E"], 4) * 0.7
    if k:
        ss = n(inv, "Shatterspleen")
        if ss: acc["Shatterspleen"] = acc.get("Shatterspleen", 0) + k * ctx.C * 4.0 * ss * min(sc["E"], 4) * ctx.dmult   # výbuch bleedujících zabitých 400 %/kus
        fr = n(inv, "Frost Relic")
        if fr: acc["Frost Relic"] = 12.0 * min(1.0, k * 5.0) * min(sc["E"], 5) * ctx.dmult * 0.5    # 300 % / 0,25 s, damage se se stacky nezvyšuje (jen poloměr)
        rd = n(inv, "Resonance Disc")
        if rd:
            cyc = 4.0 / k + 4.0                                   # 4 zabití + ~4 s let disku (odhad)
            acc["Resonance Disc"] = (1.0 / cyc) * (40.0 + 6.0) * rd * min(sc["E"], 4) * ctx.dmult * 0.5
    t = n(inv, "Unstable Tesla Coil")
    if t:
        bolts = 3 + 2 * (t - 1)
        hit(ctx, 2.0, 0.3, frozenset({"tesla"}), True, "Unstable Tesla Coil", 0.5 * bolts / 0.5 * 0.5, acc)   # uptime 50 %: zapíná se po 10 s  #(zapíná se na 10 s a vypíná na 10 s: uptime 50 %)
    return acc

def dps(inv, scen, S): return sum(dps_acc(inv, scen, S).values())

def blended(inv, S):
    return sum(SCEN[s]["w"] * dps(inv, s, S) for s in SCEN)


# ---- kandidáti a rozpočty (předpoklad: rozpočet itemů za run; viz poznámka v UI)
POOLS = {
    "W": ["Lens-Maker's Glasses", "Soldier's Syringe", "Mocha", "Crowbar", "Focus Crystal", "Armor-Piercing Rounds", "Sticky Bomb", "Tri-Tip Dagger"],
    "G": ["AtG Missile Mk. 1", "Ukulele", "Predatory Instincts", "Runald's Band", "Kjaro's Band"],
    "R": ["Pocket I.C.B.M.", "Brilliant Behemoth", "Laser Scope", "Alien Head", "Sentient Meat Hook", "Unstable Tesla Coil"],
    "B": ["Charged Perforator", "Irradiant Pearl"],
}
BUDGET = {"W": 100, "G": 60, "R": 18, "B": 6}
CAPS = {"Lens-Maker's Glasses": 10}    # tvrdý strop z wiki: 10 kusů = 100 % crit

def allocate(S, budget=BUDGET, skip=()):
    inv = {}; left = dict(budget); steps = {}
    base = blended(inv, S)
    cur = base
    while any(v > 0 for v in left.values()):
        best = None
        for pool, items in POOLS.items():
            if left[pool] <= 0: continue
            for it in items:
                if it in skip or inv.get(it, 0) >= CAPS.get(it, 10**9): continue
                inv[it] = inv.get(it, 0) + 1
                gain = blended(inv, S) - cur
                inv[it] -= 1
                if inv[it] == 0: del inv[it]
                if best is None or gain > best[0]: best = (gain, pool, it)
        if best is None or best[0] <= 1e-12:
            # nic dalšího nepřidává: zbytek rozpočtu se nevyužije
            for pool in list(left):
                left[pool] = 0
            break
        gain, pool, it = best
        inv[it] = inv.get(it, 0) + 1; left[pool] -= 1; cur += gain
        steps.setdefault(it, []).append(gain)
    return inv, steps, cur
