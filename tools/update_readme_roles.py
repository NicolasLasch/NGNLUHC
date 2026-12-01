#!/usr/bin/env python3
"""Rewrite the role list of README.md (between the markers) from tools/cards_data.py, so the README, the cards
and the in-game text card always use the same wording.  Usage: python3 tools/update_readme_roles.py
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from cards_data import ROLES  # noqa: E402

README = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "README.md")
START, END = "<!-- roles:start -->", "<!-- roles:end -->"
FACTION_ORDER = ["Imanity", "Flügel", "Werebeasts", "Ex-Machina", "Elves", "Old Deus", "Autres"]


def role_block(role):
    """Markdown of one role."""
    lines = ["#### %s (%s)" % (role["name"], "duo avec " + role["duo"] if role.get("duo") else "solo"),
             "*%s*" % role["objective"], "", "**Minage**"]
    lines += ["- **%s** : %s" % (title, text) for title, text in role["mining"]]
    lines += ["", "**Finale**"]
    for ability in role["finale"]:
        chips = ", ".join("%s %s" % (label.lower(), value) for label, value in ability["chips"])
        lines.append("- **%s** : %s%s" % (ability["title"], ability["text"], " *(%s)*" % chips if chips else ""))
    for condition in role.get("conditions", []):
        for label, text, _ in condition["options"]:
            lines.append("- *%s* — %s%s" % (condition["title"].capitalize(), label.capitalize(), " : " + text if text else ""))
    return "\n".join(lines) + "\n"


def main():
    with open(README, encoding="utf-8") as handle:
        text = handle.read()
    if START not in text or END not in text:
        sys.exit("Markers %s ... %s not found in README.md" % (START, END))
    head, rest = text.split(START, 1)
    old, tail = rest.split(END, 1)
    summaries = dict(re.findall(r"<summary><b>(.*?)</b>(.*?)</summary>", old))
    blocks = []
    for faction in FACTION_ORDER:
        key = next(k for k in summaries if k.endswith(faction) or faction in k)
        roles = [r for r in ROLES if r["faction"] == faction]
        count = re.sub(r"\d+ rôles", "%d rôles" % len(roles), summaries[key])
        body = "\n".join(role_block(r) for r in roles)
        blocks.append("<details>\n<summary><b>%s</b>%s</summary>\n\n%s\n</details>\n" % (key, count, body))
    with open(README, "w", encoding="utf-8") as handle:
        handle.write(head + START + "\n\n" + "\n".join(blocks) + "\n" + END + tail)
    print("README roles updated (%d roles)" % len(ROLES))


if __name__ == "__main__":
    main()
