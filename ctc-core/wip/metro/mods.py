"""Downloads the mods for the metro pictures (with their required libraries) from Modrinth."""
import json,sys,urllib.request,urllib.parse
out=sys.argv[1]; seen=set()
PIN={'chipped':'chipped-neoforge-1.21.1-4.0.2.jar','oh-the-biomes-weve-gone':'Oh-The-Biomes-Weve-Gone-NeoForge-2.6.3.jar','create':'create-1.21.1-6.0.10.jar'}
PINF={'Corgilib-NeoForge-1.21.1-5.0.0.10.jar','Oh-The-Trees-Youll-Grow-neoforge-1.21.1-5.3.6.jar','TerraBlender-neoforge-1.21.1-4.1.0.8.jar','geckolib-neoforge-1.21.1-4.9.3.jar','Northstar-0.6.6+1.21.1.jar'}|set(PIN.values())
PINF|=set(json.load(open('wip/metro/pins.json')))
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
for p in ('create','copycats','chipped','oh-the-biomes-weve-gone','northstar-redux','curios'): mod(p)
# 3.3: the pack's third person animations, to see our moves on top of them
import os
try:
    mod('punchymoves'); os.makedirs(out+'/../resourcepacks',exist_ok=True)
    vs=json.loads(get('https://api.modrinth.com/v2/project/fluid-foolish/version?'+urllib.parse.urlencode({'game_versions':'["1.21.1"]'}))) or json.loads(get('https://api.modrinth.com/v2/project/fluid-foolish/version'))
    f=next((f for f in vs[0]['files'] if f['primary']),vs[0]['files'][0]); open(out+'/../resourcepacks/ff.zip','wb').write(get(f['url'])); print('pack',f['filename'])
    o=out+'/../options.txt'; L=[l for l in (open(o).read().splitlines() if os.path.exists(o) else ['version:3955']) if not l.startswith('resourcePacks')]
    open(o,'w').write('\n'.join(L+['resourcePacks:["vanilla","mod_resources","file/ff.zip"]'])+'\n')
except Exception as e: print('no punchy moves',e)

# 3.5: the run that writes down what the whole pack has in it
if 'dump' in open('wip/metro/shots.txt').read():
    for p in ('terralith','regions-unexplored','incendium','nullscape','l_enders-cataclysm','createnuclear','create-diesel-generators','towns-and-towers','when-dungeons-arise','yungs-better-mineshafts','yungs-better-dungeons','yungs-better-strongholds','yungs-better-witch-huts','yungs-better-desert-temples','yungs-better-jungle-temples','yungs-better-ocean-monuments','yungs-better-nether-fortresses','yungs-better-end-island','farmers-delight','create-ore-excavation','createaddition','ae2','create-deco','lithostitched'):
        try: mod(p)
        except Exception as e: print('FAILED',p,e)

# 3.6: the Foundry with everything its recipes need, KubeJS with stand-ins for the pack's own items
if 'mfs' in open('wip/metro/shots.txt').read():
    for p in ('kubejs','createaddition','createnuclear','l_enders-cataclysm','jei'):
        try: mod(p)
        except Exception as e: print('FAILED',p,e)
    d=out+'/../kubejs/startup_scripts'; os.makedirs(d,exist_ok=True)
    open(d+'/ctc.js','w').write("""StartupEvents.registry('item', event => {
  ;['raw_voidsteel','crushed_voidsteel','voidsteel_ingot','titanium_blade','voidsteel_sword','voidsteel_battle_axe','martian_glaive','tungsten_hammer','witherite_cleaver'].forEach(n => event.create('ctc:' + n).texture('minecraft:item/netherite_ingot'))
})
StartupEvents.registry('fluid', event => { event.create('ctc:molten_voidsteel') })
""")
    d=out+'/../kubejs/server_scripts'; os.makedirs(d,exist_ok=True)
    open(d+'/ctc.js','w').write("""ServerEvents.recipes(event => {
  event.remove({ id: 'northstar:smelting/tungsten_ingot_from_raw' })
  event.replaceInput({ input: 'minecraft:crafting_table' }, 'minecraft:crafting_table', '#c:player_workstations/crafting_tables')
})
""")

# the farm of the base
if 'frm' in open('wip/metro/shots.txt').read(): mod('farmers-delight')

if 'tre' in open('wip/metro/shots.txt').read():
    for p in ('create-vibrant-vaults','createaddition'):
        try: mod(p)
        except Exception as e: print('FAILED',p,e)

if 'gui' in open('wip/metro/shots.txt').read():
    for p in ('sophisticated-storage','sophisticated-backpacks','farmers-delight','ae2','jei','createaddition','create-ore-excavation'):
        try: mod(p)
        except Exception as e: print('FAILED',p,e)

# the ore scan with shaders, as David plays
if 'sh' in open('wip/metro/shots.txt').read():
    for p in ('sodium','iris','immediatelyfast','iris-flw-compat'):
        try: mod(p)
        except Exception as e: print('FAILED',p,e)
    vs=json.loads(get('https://api.modrinth.com/v2/project/complementary-reimagined/version')); v=next((v for v in vs if '5.9.3' in v['version_number']),vs[0]); f=v['files'][0]
    os.makedirs(out+'/../shaderpacks',exist_ok=True); os.makedirs(out+'/../config',exist_ok=True)
    open(out+'/../shaderpacks/'+f['filename'],'wb').write(get(f['url'])); print('shader',f['filename'])
    open(out+'/../config/iris.properties','w').write('enableShaders='+str('sha_' in open('wip/metro/shots.txt').read()).lower()+'\nshaderPack='+f['filename']+'\nmaxShadowRenderDistance=4\ndisableUpdateMessage=true\n')
