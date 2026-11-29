import re


def solve(s):
    m = re.match(r" *([+-]?)(\d*)", s)
    if not m.group(2):
        return 0
    v = int(m.group(2)) * (-1 if m.group(1) == "-" else 1)
    return max(-2 ** 31, min(2 ** 31 - 1, v))
