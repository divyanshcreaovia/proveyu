def solve(s):
    return "".join(sorted(s, key=lambda c: (-s.count(c), c)))
