def solve(n):
    res = [0]
    for b in range(n):
        res = res + [v | (1 << b) for v in reversed(res)]
    return res
