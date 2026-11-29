def tricky(rng):
    """numbers sharing prefixes: 3, 30, 34, 303, 330, 3030, ..."""
    base = str(rng.randint(1, 9))
    s = base
    for _ in range(rng.randint(0, 8)):
        s += rng.choice([base, "0", str(rng.randint(0, 9))])
    return int(s[:rng.randint(1, min(10, len(s)))]) if int(s[:10]) <= 10**9 else int(s[:9])


def generate(rng, h):
    B = 10**9
    tests = [h.case([0]), h.case([5]), h.case([B]), h.case([0, 0, 0]), h.case([0, 1]), h.case([1, 0, 0]),
             h.case([3, 30, 34, 5, 9, 330, 303]), h.case([121, 12]), h.case([12, 121]), h.case([824, 8247]),
             h.case([8247, 824]), h.case([B, 1, 0]), h.case([B, 999999999, 9]), h.case([10, 100, 1000, 1]),
             h.case([111311, 1113]), h.case([9, 99, 999, 9999]), h.case([20, 1]), h.case([432, 43243]),
             h.case([0, 0, 1000000000]), h.case([1, 1, 1, 1, 1, 1, 1, 1])]
    for _ in range(25):
        n = rng.randint(1, 8)
        kind = rng.random()
        if kind < 0.4:
            nums = [tricky(rng) for _ in range(n)]
        elif kind < 0.7:
            nums = h.ints(rng, n, 0, rng.choice([9, 100, 1000]))
        else:
            nums = h.ints(rng, n, 0, B)
        tests.append(h.case(nums))
    for _ in range(3):
        tests.append(h.stress(h.case([tricky(rng) for _ in range(rng.randint(20, 100))])))
    tests.append(h.stress(h.case(h.ints(rng, 100, 0, B))))
    tests.append(h.stress(h.case([0] * 99 + [B])))
    tests.append(h.stress(h.case([rng.choice([3, 30, 34, 303, 330, 3030, 3303, 333, 30303]) for _ in range(100)])))
    return tests
