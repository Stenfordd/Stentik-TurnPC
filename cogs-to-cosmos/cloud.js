// Uložená hra v prohlížeči a její převod na text. Cloud a kámoše řeší net.js.
const KEYN = 'ctc-idle1';
function save() { if (!S) return; S.t = Date.now(); try { localStorage.setItem(KEYN, JSON.stringify(S)) } catch (e) { } }
function fix(o) { // doplní chybějící pole, aby šly načíst i starší uložené hry
  const n = NEW(); if (!o || !Array.isArray(o.lv) || !(o.v >= 1)) return null; if (!(o.set && o.set.e2)) o.up = 1; for (const k in n) if (o[k] === undefined || o[k] === null) o[k] = n[k]; for (const k of ['st', 'set', 'ship']) o[k] = { ...n[k], ...o[k] };
  for (const k of ['lv', 'cs', 'it', 'pw', 'sl']) n[k].forEach((d, i) => { if (o[k][i] == null) o[k][i] = d }); for (const k of ['cogs', 'life', 'total', 'alt', 'scrap', 'crates']) if (!isFinite(o[k])) o[k] = 0; return o;
}
function loadLocal() { try { return fix(JSON.parse(localStorage.getItem(KEYN))) } catch (e) { return null } }
const pack = o => btoa(unescape(encodeURIComponent(JSON.stringify(o)))), unpack = s => { try { return fix(JSON.parse(decodeURIComponent(escape(atob(s.trim()))))) } catch (e) { return null } };
const NETH = { data: () => pack(S), load: unpack, pt: o => (o || S).pt, score: () => ({ r: S.stars * 1000 + Math.log10(S.total + 1), s: S.stars, w: S.worlds, alt: S.alt, fl: floors(), look: shipLook() }) };
