def make(rng, h, triples, lo, hi, single=None):
    vals = h.distinct(rng, triples + 1, lo, hi) if hi - lo < 10**6 else []
    if not vals:
        seen = set()
        while len(vals) < triples + 1:
            v = rng.randint(lo, hi)
            if v not in seen:
                seen.add(v)
                vals.append(v)
    if single is not None:
        vals = [v for v in vals if v != single][:triples] + [single]
    s, rest = vals[-1], vals[:-1]
    nums = rest * 3 + [s]
    rng.shuffle(nums)
    return nums


def generate(rng, h):
    lo, hi = h.INT_MIN, h.INT_MAX
    tests = [h.case([lo]), h.case([hi]), h.case([0]), h.case([-1]), h.case([lo, lo, lo, hi]), h.case([hi, lo, hi, hi]),
             h.case([-1, -1, -1, 0]), h.case([0, 0, 0, -1]), h.case([7, 3, 7, 3, 7, 3, 5]), h.case([-5, -5, 2, -5])]
    for _ in range(25):
        tests.append(h.case(make(rng, h, rng.randint(0, 3), -10, 10)))
    for _ in range(10):
        tests.append(h.case(make(rng, h, rng.randint(1, 3), lo, hi)))
    for _ in range(8):
        tests.append(h.case(make(rng, h, rng.randint(10, 600), lo, hi)))
    tests.append(h.stress(h.case(make(rng, h, 9999, lo, hi))))
    tests.append(h.stress(h.case(make(rng, h, 9999, lo, hi, single=lo))))
    tests.append(h.stress(h.case(make(rng, h, 9999, -10**5, 10**5, single=-1))))
    return tests
