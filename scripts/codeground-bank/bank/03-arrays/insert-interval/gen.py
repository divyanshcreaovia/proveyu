M = 10 ** 5


def disjoint(rng, k, top=M):
    """k sorted intervals in 0..top that share no point (gap >= 1 between them, length >= 0)."""
    span = max(1, top // max(k, 1))
    out, x = [], rng.randint(0, span // 2)
    for _ in range(k):
        s = x
        e = s + rng.randint(0, max(0, span // 2 - 1))
        if e > top:
            break
        out.append([s, e])
        x = e + 1 + rng.randint(0, max(0, span - (e - s) - 1))
    return out


def new_interval(rng, iv, top):
    pts = [p for r in iv for p in r] or [0]
    mode = rng.randint(0, 4)
    if mode == 0:
        s = rng.randint(0, top)
        return [s, rng.randint(s, min(top, s + rng.randint(0, top // 3 + 1)))]
    if mode == 1:  # endpoints on existing endpoints (touching)
        a, b = sorted(rng.choice(pts) for _ in range(2))
        return [a, b]
    if mode == 2:  # just next to existing endpoints (gap of 1: no merge)
        a, b = sorted(min(top, max(0, rng.choice(pts) + rng.choice([-1, 1]))) for _ in range(2))
        return [a, b]
    if mode == 3:
        s = rng.randint(0, top)
        return [s, s]
    return [0, top]


def generate(rng, h):
    R = h.rows
    tests = [h.case(R([]), [0, 0]), h.case(R([]), [0, M]), h.case(R([[0, 0]]), [0, 0]), h.case(R([[5, 7]]), [1, 3]),
             h.case(R([[5, 7]]), [8, 9]), h.case(R([[5, 7]]), [1, 5]), h.case(R([[5, 7]]), [7, 9]), h.case(R([[5, 7]]), [4, 4]),
             h.case(R([[5, 7]]), [8, 8]), h.case(R([[1, 2], [4, 5], [7, 8]]), [3, 3]), h.case(R([[1, 2], [4, 5], [7, 8]]), [2, 7]),
             h.case(R([[1, 2], [4, 5], [7, 8]]), [0, 10]), h.case(R([[1, 2], [4, 5], [7, 8]]), [3, 6]),
             h.case(R([[0, 0], [M, M]]), [1, M - 1]), h.case(R([[0, 0], [M, M]]), [0, M]), h.case(R([[3, 3], [6, 6]]), [3, 6])]
    for _ in range(34):
        top = rng.choice([10, 20, 100, M])
        iv = disjoint(rng, rng.randint(0, 6), top)
        tests.append(h.case(R(iv), new_interval(rng, iv, top)))
    for _ in range(10):
        iv = disjoint(rng, rng.randint(50, 2000))
        tests.append(h.case(R(iv), new_interval(rng, iv, M)))
    k = 10 ** 4
    iv = disjoint(rng, k)
    tests.append(h.stress(h.case(R(iv), [iv[k // 4][0], iv[3 * k // 4][1]])))
    iv = disjoint(rng, k)
    tests.append(h.stress(h.case(R(iv), [0, M])))
    iv = disjoint(rng, k)
    tests.append(h.stress(h.case(R(iv), [M, M])))
    return tests
