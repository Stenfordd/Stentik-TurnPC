from PIL import Image
import json, colorsys
R='/home/claude/stentik-turnpc/ctc-core/src/main/resources/assets/ctccore/'; T=R+'textures/item/'
H=lambda c:tuple(int(c[i:i+2],16) for i in(0,2,4))+(255,)
P=dict(D='4a2e10',b='8c6420',g='c89a34',Y='f2c84c',L='ffe88c',W='ffffff',w='dfe6ee',s='9aa6b8',S='5f6c80',K='1c1a24',k='34303e',c='2a94b8',C='58dcf4',i='b8f6ff',
 v='4a2890',V='8a54dc',p='c8a0ff',o='c0561c',O='f08a30',r='8a1c20',R='d83a3a',t='1c6a66',T='38b0a0',e='8ff0dc',n='141c44',N='2c4490',B='5c86e0',q='5a2c20',Q='a8583a',z='d88a60')
def art(name,rows):
    im=Image.new('RGBA',(16,16))
    assert len(rows)==16,(name,len(rows))
    for y,r in enumerate(rows):
        assert len(r)==16,(name,y,len(r))
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),H(P[ch]))
    im.save(T+name+'.png'); return im
def recolour(src,name,f):
    im=Image.open(T+src+'.png').convert('RGBA')
    for y in range(16):
        for x in range(16):
            r,g,b,a=im.getpixel((x,y))
            if a: im.putpixel((x,y),f(r,g,b)+(255,))
    return im
def hue(kind):
    def f(r,g,b):
        h,s,v=colorsys.rgb_to_hsv(r/255,g/255,b/255)
        if s<.12: q=(h,s,v)
        elif .4<h<.62: q=(.76,min(1,s*1.0),v) if kind==2 else (.09,s*.75,min(1,v*1.15))         # the core
        elif h>.09: q=(.58,s*.45,min(1,v*1.02)) if kind==2 else (.74,s*.75,v*.62)                 # the ring
        else: q=(.13,.75,min(1,v*1.1)) if kind==2 else (.13,.75,min(1,v*1.15))                     # the four bars
        return tuple(int(c*255) for c in colorsys.hsv_to_rgb(*q))
    return f
out={}
for k in(2,3):
    im=recolour('sky_core_t1','',hue(k))
    for x,y in ():
        im.putpixel((x,y),H(P['Y'])); 
    im.save(T+f'sky_core_t{k}.png'); out[f'sky_core_t{k}']=im
out['storm_lens']=art('storm_lens',[
'................','.....DbbbbD.....','...DbYggggYbD...','..DgLncBBcnYgD..','..bYnBCiiCBnYb..','.DgnBCWiiCCBngD.','.bgcCWiiiCCCcgb.','.bgBiiiCiiCCBgb.','.bgBiCCiiWiCBgb.','.bgcCCCCiiiCcgb.','.DgnBCCCiCCBngD.','..bYnBCCCCBnYb..','..DgYncBBcnYgD..','...DbYggggYbD...','.....DbbbbD.....','................'])
out['zenith_lens']=art('zenith_lens',[
'.......LL.......','.....DYYYYD.....','..LDbYvvvvYbDL..','..DgYvVVVVvYgD..','..bYvVpppppvYb..','.DgvVpWWpVVVvgD.','.YYvVpWppLVVvYY.','LYvVppppLWLVVvYL','LYvVpppLWWWLVvYL','.YYvVVppLWLVvYY.','.DgvVVVVpLVVvgD.','..bYvVVVVVVvYb..','..DgYvVVVVvYgD..','..LDbYvvvvYbDL..','.....DYYYYD.....','.......LL.......'])
out['star_astrolabe']=art('star_astrolabe',[
'.......YY.......','......Y..Y......','.......YY.......','.....DbggbD.....','...DgYLYYYYgD...','..DgYnnnnnnYgD..','..bYnNWNNNNnYb..','.DYnNNNNLNNNnYD.','.bYnWNNLWLNNnYb.','.bYnNNLWWWLNnYb.','.DYnNNNLWLNWnYD.','..bYnNNNLNNnYb..','..DgYnnWnnnYgD..','...DgYYYYYYgD...','.....DbggbD.....','................'])
out['tide_conch']=art('tide_conch',[
'................','.........DD.....','........DzzD....','.......DzwzD....','......qzWwzq....','.....qzwzzzqD...','....qzWwzQzzq...','...tzwzzQzzzQq..','..tTeezQzzzzQq..','.tTeWeTQzzzQQq..','.tTeeCTTzzQQq...','.tTeCCeTtQQq....','..tTeeeTTtq.....','...tTTTTt.......','....tttt........','................'])
out['eclipse_locket']=art('eclipse_locket',[
'.....g....g.....','....g......g....','....g......g....','.....g....g.....','......bggb......','....DbYYYYbD....','...DYLOOOOYYD...','..DYLOOkkkOYYD..','..bYOOkKKKkOYb..','..bLOkKKKKKkYb..','..bYOkKKvKKkYb..','..bYOkKKKKKkYb..','..DYYOkKKKkYYD..','...DYYkkkkYYD...','....DbYYYYbD....','......DDDD......'])
out['storm_capacitor']=art('storm_capacitor',[
'.......WW.......','......iCCi......','.....DbggbD.....','.....bYLYYb.....','....SssssssS....','....QzQQQzQq....','....SCiCCCcS....','....SCiiCCcS....','....SCCWiCcS....','....SCiWCCcS....','....SCWCCCcS....','....SCCiCCcS....','....QzQQQzQq....','....SssssssS....','....DbggggbD....','.....DDDDDD.....'])
out['chrono_key']=art('chrono_key',[
'..DbggbD........','.DYLYYYYD.......','DYLwwwwYYD......','bYwwKwwwYb......','gYwwKwwwYg......','gYwwKKKwYg......','bYwwwwwwYb......','DYYwwwwYYD......','.DYYYYYYYb......','..DbggbDYYb.....','.........YYb....','..........YVb...','.........gYpYb..','..........gYYYb.','.........gY.gYYb','..........g..gb.'])
for n in out: json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"ctccore:item/"+n}},open(R+f'models/item/{n}.json','w'))
W=Image.new('RGB',(9*170,176),(60,60,66))
for i,(n,im) in enumerate(out.items()): q=im.resize((160,160),0); W.paste(q,(i*170+5,8),q)
W.save('/tmp/i2.png')
