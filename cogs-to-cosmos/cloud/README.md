# Cloud save a žebříček pro Cogs to Cosmos: Idle

Hra běží i bez cloudu, jen se ukládá pouze v prohlížeči. Zapnutí cloudu zabere asi dvě minuty a stačí jednou:

1. Otevři **script.google.com** a dej **Nový projekt**. Nedávej to do projektu server panelu.
2. Smaž, co tam je, a vlož celý obsah souboru `Code.gs` z této složky. Ulož.
3. **Nasadit → Nové nasazení → ozubené kolečko → Webová aplikace.**
   - Spustit jako: **Já**
   - Kdo má přístup: **Kdokoli**
4. Potvrď **Nasadit** a zkopíruj adresu, která končí na `/exec`.
5. Vlož ji do `cloud.js` na řádek `const CLOUD_URL = '';` mezi uvozovky.

Každý hráč má v nastavení svůj kód `XXXX-XXXX-XXXX`. Kód zadá na jiném zařízení a pokračuje tam.
Kdo kód zná, může hru načíst i přepsat, takže se nemá posílat dál. V žebříčku jsou vidět jen jména a výsledky.
