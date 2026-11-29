def generate(rng, h):
    def pairs(v, t):
        return sum(1 for i in range(len(v)) for j in range(i + 1, len(v)) if v[i] + v[j] == t)

    def unique_case(n, lo, hi):
        while True:
            v = h.ints(rng, n, lo, hi)
            i, j = rng.sample(range(n), 2)
            t = v[i] + v[j]
            if pairs(v, t) == 1:
                return h.case(v, t)

    def parity_case(n, lo, hi, i, j):
        # all values even except one odd value o; the only even partner e appears once, so (i, j) is the only pair
        e = 2 * rng.randint(lo // 2, hi // 2)
        o = 2 * rng.randint(lo // 2, hi // 2 - 1) + 1
        v = []
        while len(v) < n:
            x = 2 * rng.randint(lo // 2, hi // 2)
            if x != e:
                v.append(x)
        v[i], v[j] = o, e
        return h.case(v, o + e)

    M = 5 * 10 ** 8
    tests = [h.case([1, 2], 3), h.case([-M, M], 0), h.case([M, M], 2 * M), h.case([-M, -M], -2 * M), h.case([0, 0], 0),
             h.case([1, 5, 5, 3], 10), h.case([5, 1, 1, 9], 14), h.case([4, 4, 1, 2], 8), h.case([7, -3, 2, 10], 7),
             h.case([1, 2, 3, 4, 5, 6, 7, 8, 9, 10], 19)]
    for _ in range(32):
        tests.append(unique_case(rng.randint(2, 10), -20, 20))
    for _ in range(6):
        tests.append(unique_case(rng.randint(2, 10), -M, M))
    for _ in range(8):
        n = rng.randint(100, 800)
        tests.append(unique_case(n, -M, M))
    for _ in range(4):
        n = rng.randint(100, 3000)
        i, j = sorted(rng.sample(range(n), 2))
        tests.append(parity_case(n, -1000, 1000, i, j))
    n = 90000
    tests.append(h.stress(parity_case(n, 0, 19998, n - 2, n - 1)))    # the pair is at the very end
    tests.append(h.stress(parity_case(n, 0, 19998, n - 1, 0)))
    tests.append(h.stress(parity_case(40000, -M, M - 2, 12345, 33333)))
    return tests
