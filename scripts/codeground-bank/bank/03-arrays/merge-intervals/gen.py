def iv(rng, n, hi, maxlen):
    out = []
    for _ in range(n):
        s = rng.randint(0, hi)
        out.append([s, min(hi, s + rng.randint(0, maxlen))])
    return out


def generate(rng, h):
    B = 10 ** 9
    t = [h.case([[0, 0]]), h.case([[0, B]]), h.case([[B, B], [0, 0]]), h.case([[1, 2], [2, 3], [3, 4]]),
         h.case([[3, 4], [2, 3], [1, 2]]), h.case([[1, 2], [3, 4], [5, 6]]), h.case([[5, 6], [1, 2], [3, 4]]),
         h.case([[1, 5], [1, 5], [1, 5]]), h.case([[1, 10], [2, 3], [4, 5], [6, 7]]), h.case([[2, 3], [1, 10]]),
         h.case([[0, B], [5, 5], [B, B]]), h.case([[1, 3], [4, 6]]), h.case([[4, 6], [1, 4]])]
    for _ in range(34):
        n = rng.randint(1, 8)
        hi, ml = rng.choice([(10, 3), (30, 5), (B, B // 4)])
        t.append(h.case(iv(rng, n, hi, ml)))
    for _ in range(4):
        n = rng.randint(30, 60)
        t.append(h.case(iv(rng, n, 1000, rng.choice([5, 30]))))
    N = 10 ** 4
    t.append(h.stress(h.case(iv(rng, N, B, 10 ** 5))))
    d = [[2 * i * 1000, 2 * i * 1000 + 999] for i in range(N)]       # all disjoint, shuffled
    rng.shuffle(d)
    t.append(h.stress(h.case(d)))
    c = [[i * 100000, (i + 1) * 100000] for i in range(N)]          # a chain of touching intervals, shuffled
    rng.shuffle(c)
    t.append(h.stress(h.case(c)))
    t.append(h.stress(h.case([[B // 2 - i, B // 2 + i] for i in range(N)])))  # nested
    return t
