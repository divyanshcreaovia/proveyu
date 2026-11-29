def solve(s):
    count = {}
    for c in s:
        count[c] = count.get(c, 0) + 1
    order = sorted(count, key=lambda c: (-count[c], c))
    return "".join(c * count[c] for c in order)
