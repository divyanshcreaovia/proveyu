def generate(rng, h):
    vals = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 15, 19, 20, 21, 30, 40, 50, 60, 70, 88, 100, 101, 199, 200, 499, 500, 501,
            888, 999, 1001, 1999, 2000, 3888, 9999]
    for _ in range(30):
        vals.append(rng.randint(1, rng.choice([100, 1000, 10**5])))
    tests = [h.case(v) for v in dict.fromkeys(vals)]
    for v in (10**5, 99999, 99888, 98765):
        tests.append(h.stress(h.case(v)))
    return tests
