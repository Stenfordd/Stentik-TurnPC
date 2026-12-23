"""Downloads the mods for the metro pictures (with their required libraries) from Modrinth."""
import json,sys,urllib.request,urllib.parse
out=sys.argv[1]; seen=set()
PIN={'chipped':'chipped-neoforge-1.21.1-4.0.2.jar','oh-the-biomes-weve-gone':'Oh-The-Biomes-Weve-Gone-NeoForge-2.6.3.jar','create':'create-1.21.1-6.0.10.jar'}
PINF={'Corgilib-NeoForge-1.21.1-5.0.0.10.jar','Oh-The-Trees-Youll-Grow-neoforge-1.21.1-5.3.6.jar','TerraBlender-neoforge-1.21.1-4.1.0.8.jar','geckolib-neoforge-1.21.1-4.9.3.jar'}|set(PIN.values())
def get(u): return urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'ctc-core-ci'})).read()
def mod(p):
    if p in seen: return
    q=urllib.parse.urlencode({'loaders':'["neoforge"]','game_versions':'["1.21.1"]'})
    vs=json.loads(get(f'https://api.modrinth.com/v2/project/{p}/version?{q}'))
    if not vs: print('no version',p); return
    v=next((v for v in vs for f in v['files'] if f['filename'] in PINF),vs[0])
    if v['project_id'] in seen: return
    seen.update((p,v['project_id']))
    f=next((f for f in v['files'] if f['primary']),v['files'][0])
    print(p,f['filename']); open(out+'/'+f['filename'],'wb').write(get(f['url']))
    for d in v['dependencies']:
        if d['dependency_type']=='required' and d.get('project_id'): mod(d['project_id'])
for p in ('create','chipped','oh-the-biomes-weve-gone'): mod(p)
