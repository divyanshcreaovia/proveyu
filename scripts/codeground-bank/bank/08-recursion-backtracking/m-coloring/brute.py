from itertools import product


def solve(n, edges, m):
    for colors in product(range(min(m, n)), repeat=n):
        if all(colors[u] != colors[v] for u, v in edges):
            return True
    return False
