def solve(a, b):
    if b == 0:
        return 1
    half = solve(a, b // 2)
    sq = half * half
    return sq * a if b % 2 == 1 else sq
