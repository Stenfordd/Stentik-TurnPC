# Cloud a žebříček pro Cogs to Cosmos: Idle a Bohobijce

Jeden skript obsluhuje obě hry. Hry běží i bez něj, jen se ukládají pouze v prohlížeči a nejsou vidět kámoši.
Zapnutí zabere asi dvě minuty a stačí jednou:

1. Otevři **script.google.com** a dej **Nový projekt**. Nedávej to do projektu server panelu.
2. Smaž, co tam je, a vlož celý obsah souboru `Code.gs` z této složky. Ulož.
3. **Nasadit → Nové nasazení → ozubené kolečko → Webová aplikace.**
   - Spustit jako: **Já**
   - Kdo má přístup: **Kdokoli**
4. Potvrď **Nasadit** a zkopíruj adresu, která končí na `/exec`.
5. Vlož ji do souboru `net.js` na řádek `const CLOUD_URL = '';` mezi uvozovky, a to v `cogs-to-cosmos/` i v `bohobijec/`.

Když později změníš `Code.gs`: **Nasadit → Spravovat nasazení → tužka → Verze: Nová verze → Nasadit.** Adresa zůstane stejná.

Každý hráč má kód `XXXX-XXXX-XXXX`, společný pro obě hry. Zadá ho na jiném zařízení a pokračuje tam.
Kdo kód zná, může hru načíst i přepsat, takže se nemá posílat dál. V žebříčku jsou vidět jen jména a výsledky.
Vejde se 40 hráčů na hru. Když někdo zlobí, vyplň nahoře v `Code.gs` jeho jméno a spusť `smazHrace`.
