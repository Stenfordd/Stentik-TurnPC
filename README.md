# Stentik Servers – ovládací panel

Stránka: **https://stenfordd.github.io/Stentik-TurnPC/**

Kamarádi se tam přihlásí heslem a můžou spustit / restartovat / zastavit Minecraft servery a používat živou konzoli
na Stentikově PC (CREATE: Cogs to Cosmos, ATM10, …). Běží vždy jen jeden server.

## Jak to funguje
`index.html` (GitHub Pages) ⇄ `apps-script/Code.gs` (Google Apps Script, drží heslo a příkazy)
⇄ `stentik-agent.exe` na PC (spouští servery, posílá stav a hráče).

## Nastavení (jednou)
1. **Apps Script:** obsah `apps-script/Code.gs` vlož do projektu na script.google.com →
   *Nasadit → Spravovat nasazení → ✏️ → Verze: Nová verze → Nasadit* (adresa zůstane stejná).
2. **PC:** stáhni `download/stentik-agent.exe` a spusť ho. Najde servery, zeptá se na heslo
   panelu a sám se spáruje. Pak běží na pozadí a startuje s Windows.

Přidat další server: spusť `stentik-agent.exe` znovu → „Ano“ → najde i nové složky.

## Soubory
- `index.html`, `config.js`, `icon.svg` – stránka
- `skyblock.html` – Hypixel SkyBlock guide (ironman coop). Data se aktualizují importem exportu ze SkyCryptu (záložka Data). S GitHub tokenem se save nahraje do `data/skyblock/` a vidí ho všichni. Záložka Mayor čte Hypixel API, záloha `data/election.json` se obnovuje workflow `skyblock-election.yml`.
- `cogs-to-cosmos/`, `automat/`, `bohobijec/`, `odraz/`, `dno/` – mobilní hry, každá samostatná stránka. Cloud save pro Cogs to Cosmos: `cogs-to-cosmos/cloud/README.md`.
- `apps-script/Code.gs` – API
- `agent/` – zdrojový kód agenta (Go), `download/stentik-agent.exe` – hotový program
