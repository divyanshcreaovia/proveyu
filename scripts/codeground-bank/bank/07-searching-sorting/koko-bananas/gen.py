def generate(rng, h):
    B = 10**9
    tests = [h.case([1], 1), h.case([1], 5), h.case([B], 1), h.case([B], B), h.case([B], B - 1), h.case([5, 5, 5, 5], 4),
             h.case([5, 5, 5, 5], 8), h.case([5, 5, 5, 5], 20), h.case([5, 5, 5, 5], 21), h.case([1, 1, 1, 100], 4),
             h.case([B, B, B], 3), h.case([B, B, B], 6), h.case([B] * 10, B), h.case([3, 6, 7, 11], 4)]
    tests.append(h.case([B] * 10**4, B))                   # hours at speed 1: 10^13 (overflow)
    tests.append(h.case([B] * 10**4, 2 * 10**4))
    for _ in range(30):
        n = rng.randint(1, 10)
        piles = h.ints(rng, n, 1, rng.choice([10, 100, 1000]))
        tests.append(h.case(piles, rng.randint(n, max(n, sum(piles) + 2))))
    for _ in range(8):
        n = rng.randint(50, 200)
        piles = h.ints(rng, n, 1, 2000)
        tests.append(h.case(piles, rng.randint(n, 3 * n)))
    n = 10**4
    piles = h.ints(rng, n, 1, B - 1)
    piles[rng.randrange(n)] = B
    tests.append(h.stress(h.case(piles, n)))                # answer = the largest pile, 10^9
    piles = h.ints(rng, n, B // 2, B)
    tests.append(h.stress(h.case(piles, 10**7 + 12345)))
    piles = h.ints(rng, n, 1, B)
    tests.append(h.stress(h.case(piles, B)))
    return tests
