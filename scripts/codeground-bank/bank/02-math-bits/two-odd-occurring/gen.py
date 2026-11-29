def make(rng, h, pairs, lo, hi):
    seen, vals = set(), []
    while len(vals) < pairs + 2:
        v = rng.randint(lo, hi)
        if v not in seen:
            seen.add(v)
            vals.append(v)
    nums = vals[:pairs] * 2 + vals[pairs:]
    rng.shuffle(nums)
    return nums


def generate(rng, h):
    B = 10**9
    tests = [h.case([B, -B]), h.case([-B, B - 1]), h.case([B, B - 1, 5, 5]), h.case([3, 1]), h.case([-3, -1, -2, -2]),
             h.case([0, -1, 7, 7]), h.case([6, 2, 2, 4, 4, 9]), h.case([1, 1, 2, 2, 3, 4]), h.case([5, 6, 1, 1, 2, 2]),
             h.case([-B, 1, -B, 0]), h.case([B, -1])]
    for _ in range(25):
        tests.append(h.case(make(rng, h, rng.randint(0, 4), -10, 10)))
    for _ in range(10):
        tests.append(h.case(make(rng, h, rng.randint(0, 4), -B, B)))
    for _ in range(8):
        tests.append(h.case(make(rng, h, rng.randint(10, 600), -B, B)))
    tests.append(h.stress(h.case(make(rng, h, 14999, -B, B))))
    tests.append(h.stress(h.case(make(rng, h, 14999, 0, B))))
    tests.append(h.stress(h.case(make(rng, h, 14999, -B, -1))))
    return tests
