def make(rng, h, pairs, lo=-30000, hi=30000, single=None, where="random"):
    vals = h.distinct(rng, pairs + 1, lo, hi)
    if single is not None:
        vals = [v for v in vals if v != single][:pairs] + [single]
    s, rest = vals[-1], vals[:-1]
    nums = rest + rest
    rng.shuffle(nums)
    if where == "first":
        nums.insert(0, s)
    elif where == "last":
        nums.append(s)
    else:
        nums.insert(rng.randint(0, len(nums)), s)
    return nums


def generate(rng, h):
    tests = [h.case([-30000]), h.case([30000]), h.case([0]), h.case([5, 5, -30000]), h.case([30000, -30000, -30000]),
             h.case([1, 2, 1]), h.case([3, 3, 2, 2, 1]), h.case([-7, 4, 4]), h.case([9, 9, 8, 7, 7, 8, 6])]
    for _ in range(30):
        tests.append(h.case(make(rng, h, rng.randint(1, 5), -10, 10)))
    for _ in range(12):
        tests.append(h.case(make(rng, h, rng.randint(10, 1500))))
    tests.append(h.stress(h.case(make(rng, h, 14999, where="last"))))
    tests.append(h.stress(h.case(make(rng, h, 14999, where="first", single=-30000))))
    tests.append(h.stress(h.case(make(rng, h, 14999, single=0))))
    return tests
