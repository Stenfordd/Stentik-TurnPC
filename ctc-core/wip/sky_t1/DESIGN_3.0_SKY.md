# CtC 3.0 Sky dimension - Gemini answer (15 Dec 2026), parked for implementation

S1 Dimension: void below; walkable cloud sea Y 40-68 (white wool core, calcite underside, white stained glass wisps);
floating islands Y 85-130 (20-45 wide, 12-24 thick; grass/moss or coarse dirt+andesite top, stone/andesite/tuff with
copper and zinc ore, deepslate/tuff underside, spruce trees); high non-solid cloud ceiling Y 225-255.
Return: below Y -64 -> Overworld same X/Z at Y 335 with 5 s Slow Falling.
Rings from 0,0: safe arrival R 0-180 (Y 115, no hostiles, 2 scenic islands); T1 R 380-460 at 0/120/240 deg, Y 130
(foundry N, windmill bastion SE, clockwork dock SW), gold beam #F4CE62 from lodestone while uncleared; T2 R 900 Y 145 (3 locked);
T3 R 1400 Y 160 (2); T4 R 1900 Y 175 (2); T5 R 2500 north Y 195 (1 grand ruin). Locked = Coming Soon plaque, no beam, no entry.
Between: salvage islets every ~220 (Lootr barrel: brass nuggets, iron, coal, gunpowder); airship wrecks every ~450 Y 110-150
(1-2 sail skirmishers + chest); optional Big Cannons targets near Ring 1 (balloons / flak buoys Y 135-150, gunpowder+brass).
Atmosphere: sky #5B9BD5, fog #C8E0F4, water #3F96C8, water fog #1B4D6E, grass #78B862, foliage #6FA85B,
fog start 160 end 420 (needs client fog hook), fixed_time 4000, ambient_light 0.15, particles white_ash 0.004,
wind = ambient.basalt_deltas.loop pitch 1.35 vol 0.15 (pitch needs code), chime amethyst pitch 0.6 vol 0.08 mood 6000.

S2 Rewards (per player). First clear: unlock Mastery Lv 4; gadget per arena (foundry steam_pressure_flask, windmill sail_charm,
dock brass_chronometer); 1 sky_core_t1; 3 Mastery Shards; 1 amplifier (use Brass Amplifier); 1 chip; mast flag
(gilded if Overclock); 12 brass ingot, 4 precision mechanism, 4 electron tube, 16 gunpowder; Overclock +1 overclocked_cache_t1
(2 shards, 4 precision mechanism, 1 sky_core_t1, +2 Mastery XP).
Repeat: 1 shard, 4 brass ingot, 1 precision mechanism, 8 gunpowder; Overclock +1 shard +1 electron tube; gilded flag on first Overclock clear.

S3 Champions (phase 1 sabotage 4 nodes + 4-6 escorts; phase 2 100-50 %; phase 3 Overdrive <50 %; Overclock +25 % HP, faster cadence):
- steam_foreman (foundry): 280 HP (350), armour 10, KB resist 0.4, dmg 9 (11). Steam Shield -35 % dmg; Piston Stomp 1.2 s telegraph
  4 b AoE 9 + knockback; Flame Sweep 120 deg 3 s, 4 per 0.5 s + 3 s burn. Overdrive: double stomp 11, sweep 180 deg.
  Counter: 4 steam valves recharge 18 s (14 s), hit one within 6 b of him -> shield off 6 s + 1.5 s stun.
- gale_captain (windmill): 220 HP (275), armour 6, speed 0.34, dmg 8 (10). Cutlass Lunge 0.8 s telegraph 6 b dash 8; Cyclone
  Vortex R 7 3.5 s pull + 3 per 0.5 s; summons 2 sail skirmishers. Overdrive: Sky-Pirate Volley 3 wind charges 7 + KB, lunge 10.
  Counter: 4 updraft fans launch 9 b; falling hit +50 % plunge crit and cancels vortex.
- gear_warden (dock): 250 HP (312), armour 8, dmg 9 (11). Cogwheel Guard 2.5 s front block -> Wrench Slam 10; Clockwork
  Ricochet 2 s telegraph bouncing cog 8; summons 2 cog crawlers. Overdrive: Haste Overwind (Speed II, fast swings 4 s every 14 s, 11),
  2 cogs. Counter: 4 pylons -> 6 s Chrono-Slow field (Slowness II on warden/crawlers, cogs 50 % slower, players Speed I + Haste I).

S4 Coming Soon plaque: textures/block/sky/coming_soon_sign.png (64x32). Tooltip: "Sealed Sky Ruin — Unlocks in a future CtC update."

Round 2 (15 Dec): data/ctccore/structure/sky/*.nbt (T2-T5 locked ruins, T5 = 4 pieces 36x48x36 at +0/+36, arrival hub, 3 salvage islets, sloop + frigate wrecks, watch balloon + flak buoy) and loot_table/chests/sky/*.json. All block ids vanilla/Create, markers checked.
