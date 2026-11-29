from itertools import product


def solve(n):
    out = []
    for p in product("()", repeat=2 * n):
        bal = 0
        for ch in p:
            bal += 1 if ch == "(" else -1
            if bal < 0:
                break
        if bal == 0:
            out.append("".join(p))
    return sorted(out)
