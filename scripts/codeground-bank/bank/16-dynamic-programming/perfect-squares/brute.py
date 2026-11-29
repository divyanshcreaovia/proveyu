def solve(n):
    # try 1, 2, 3 squares by direct search; 4 squares always suffice (Lagrange)
    squares = [i * i for i in range(1, n + 1) if i * i <= n]
    sq = set(squares)
    if n in sq:
        return 1
    for a in squares:
        if n - a in sq:
            return 2
    for a in squares:
        for b in squares:
            if n - a - b in sq:
                return 3
    return 4
