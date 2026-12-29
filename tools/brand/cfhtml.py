"""Turns docs/curseforge/description.md into the two files that are pasted into CurseForge, with full image links."""
import html
import os
import re

D = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../docs/curseforge")
RAW = "https://raw.githubusercontent.com/PCPx00/golem-garage/main/docs/curseforge/"
md = open(os.path.join(D, "description.md"), encoding="utf-8").read()
open(os.path.join(D, "description_curseforge.md"), "w", encoding="utf-8").write(md.replace("](img/", "](" + RAW + "img/"))


def link(s):
    return re.sub(r"\[(.+?)\]\((.+?)\)", r'<a href="\2">\1</a>', html.escape(s, quote=False))


out = []
for b in md.strip().split("\n\n"):
    linked = re.fullmatch(r"\[(!\[.*?\]\(.*?\))\]\((.*?)\)", b)
    b, to = (linked[1], linked[2]) if linked else (b, None)
    m = re.fullmatch(r"!\[(.*?)\]\((.*?)\)", b)
    if m:
        img = '<img src="%s" alt="%s" width="840" />' % (RAW + m[2], html.escape(m[1]))
        out.append('<p style="text-align: center;">%s</p>' % ('<a href="%s">%s</a>' % (to, img) if to else img))
    elif b.startswith("1. "):
        out.append("<ol>\n" + "\n".join("<li>%s</li>" % link(l.split(". ", 1)[1]) for l in b.split("\n")) + "\n</ol>")
    else:
        out.append('<p style="text-align: center;">%s</p>' % link(b))
open(os.path.join(D, "description_curseforge.html"), "w", encoding="utf-8").write("\n".join(out) + "\n")
