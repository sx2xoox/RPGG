"""Registry shared by tools/pack/art/skill_icons.py and its motif modules (skill_icons_<class>.py)."""
ICONS = {}      # sid -> dict(cls, kind, comment, fn, keys, noline)


def icon(cls, sid, comment, keys=None, noline="", kind="skill"):
    def deco(fn):
        assert sid not in ICONS, sid
        ICONS[sid] = dict(cls=cls, kind=kind, comment=comment, fn=fn, keys=keys or {}, noline=noline)
        return fn
    return deco


def ult(cls, sid, comment, keys=None, noline=""):
    return icon(cls, sid, comment, keys, noline, kind="ult")


def spec(cls, sid, comment, keys=None, noline=""):
    return icon(cls, sid, comment, keys, noline, kind="spec")
