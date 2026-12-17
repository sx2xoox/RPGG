"""Generates tools/client/scripts/menus_art.yml: opens menu backgrounds in a real double chest with
the plugin's exact title composition, fills every button slot with its gui/<name> item model, and
captures inline-icon chat lines."""
import json, sys
from pathlib import Path
REPO = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(REPO / 'tools/pack'))
from gen import menus
G = json.load(open(REPO / 'plugin/src/main/resources/glyphs.json'))['glyphs']
def sp(n):
    return chr(0xF000 + n) if n > 0 else chr(0xF800 - n)
def title(name, text):
    g = G['menu.bg.' + name]
    # root must be an unstyled empty component (children inherit the root style, like Component.empty())
    parts = [{"text": ""}, {"text": sp(-8), "font": "resona:space"},
             {"text": g['char'], "font": "resona:menu", "color": "white", "shadow_color": 0},
             {"text": sp(-g['width'] + 8), "font": "resona:space"},
             {"text": text, "color": "white"}]
    return '[' + ','.join('{' + ','.join(f'{k}:{json.dumps(v, ensure_ascii=False)}' for k, v in p.items()) + '}' for p in parts) + ']'
ITEMS = ['diamond', 'golden_apple', 'iron_sword', 'bow', 'emerald', 'book', 'amethyst_shard', 'bread']
def slotcmd(i, model):
    # double chest: RIGHT half (x+1) = slots 0-26, LEFT half (x) = 27-53
    blk, s = ('~1 ~ ~2', i) if i < 27 else ('~ ~ ~2', i - 27)
    item = f'paper[item_model="resona:{model}"]' if model else ITEMS[i % len(ITEMS)]
    return f'execute at {{player}} run item replace block {blk} container.{s} with {item}'
steps = [{'wait_join': 300},
         {'server': ['time set noon', 'weather clear', 'gamemode creative {player}', 'clear {player}',
                     'execute as {player} at @s align xyz run tp @s ~0.5 ~ ~0.5 0 10']},
         {'wait_world': 180}, 'clear_chat']
for name in (sys.argv[1:] or ['main', 'waystones', 'character_select', 'forge_salvage', 'journal']):
    spec = menus.LAYOUTS[name]
    rows = spec['rows']
    cmds = ['execute at {player} run setblock ~ ~ ~2 air', 'execute at {player} run setblock ~1 ~ ~2 air']
    nm = title(name, spec['mock_title'])
    if rows == 6:
        cmds += [f'execute at {{player}} run setblock ~ ~ ~2 chest[facing=north,type=left]{{CustomName:{nm}}}',
                 f'execute at {{player}} run setblock ~1 ~ ~2 chest[facing=north,type=right]{{CustomName:{nm}}}']
        for i, v in spec['slots'].items():
            cmds.append(slotcmd(i, v.split(':', 1)[1] if v.startswith('button:') else None))
    else:
        continue
    steps += [{'server': cmds}, {'look': [0, 29]}, {'wait': 2}, {'click': 'right'}, {'wait': 2}, {'move': [8, 8]}, {'wait': 1},
              {'screenshot': 'menu_' + name}, {'key': 'Escape'}, {'wait': 1}]
# hover a class emblem tooltip-free shot already covered; inline icon chat lines
ic = lambda n: {"text": G[n]['char'], "font": "resona:icons", "color": "white", "shadow_color": 0}
def line(names, label):
    parts = [{"text": ""}]
    for n in names:
        parts += [ic(n), {"text": " "}]
    parts.append({"text": label, "color": "#ede6d6"})
    return 'tellraw {player} ' + json.dumps(parts, ensure_ascii=False)
stat = sorted(k for k in G if k.startswith('icon.stat.'))
steps += [{'server': ['execute at {player} run setblock ~ ~ ~2 air', 'execute at {player} run setblock ~1 ~ ~2 air']}, 'clear_chat',
          {'server': [line(stat[:22], 'stats A'), line(stat[22:], 'stats B'),
                      line(sorted(k for k in G if k.startswith('icon.element.') or k.startswith('icon.currency.')), 'element / currency'),
                      line(sorted(k for k in G if k.startswith('icon.class.') and not k.endswith('emblem')), 'Vanguard Seeker Arcanist Cantor'),
                      line(sorted(k for k in G if k.startswith('icon.class.') and k.endswith('emblem')), 'class emblems (16px)'),
                      line(sorted(k for k in G if k.startswith('icon.ui.') and 'rarity' not in k)[:20], 'ui A'),
                      line(sorted(k for k in G if k.startswith('icon.ui.'))[20:], 'ui B')]},
          {'key': 't'}, {'wait': 1}, {'screenshot': 'chat_icons'}, {'key': 'Escape'}]
import yaml
doc = {'name': 'menus_art', 'client': {'size': '1280x720', 'gui_scale': 2, 'install_pack': 'auto', 'render_distance': 4},
       'server': {'op': True}, 'steps': steps}
hdr = "# Art QA: real-client captures of menu backgrounds (exact Menu.title composition in a double chest,\n# every button slot filled with its gui/<name> item model) and inline icon chat lines.\n# Regenerate: python3 tools/client/scripts/gen_menus_art.py <layout>...\n"
open(REPO / 'tools/client/scripts/menus_art.yml', 'w').write(hdr + yaml.safe_dump(doc, allow_unicode=True, sort_keys=False, width=10000))
print(len(steps))
