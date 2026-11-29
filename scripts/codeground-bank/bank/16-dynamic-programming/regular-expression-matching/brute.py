import re


def solve(s, p):
    # Python's regular expressions have exactly these rules for letters, "." and "x*"
    return re.fullmatch(p, s) is not None
