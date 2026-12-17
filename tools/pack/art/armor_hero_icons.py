"""Inventory icons of the hero armor sets (interim: filled in below)."""


def icons(Icon):
    import armor_icons_heavy as H
    art, note = H.D["helmet_tundra"]
    rows = art.strip("\n").split("\n")
    return [Icon("heavy_helmet_tundra__cantor", rows, H.K["tundra"], note)]
