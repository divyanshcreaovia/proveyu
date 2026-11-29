def solve(a, b):
    # bit-parallel LCS (Hyyroe): bit j of v is 0 where column j of the DP row increases
    m = len(b)
    full = (1 << m) - 1
    pos = {}
    for j, ch in enumerate(b):
        pos[ch] = pos.get(ch, 0) | (1 << j)
    v = full
    for ch in a:
        u = v & pos.get(ch, 0)
        v = ((v + u) | (v - u)) & full
    return m - bin(v).count("1")
