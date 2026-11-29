def generate(rng, h):
    tests = [h.case([5]), h.case([1, 2]), h.case([1, 2, 3]), h.case([-10, -3, 0, 5, 9]), h.case([1, 2, 3, 4, 5, 6]),
             h.case(list(range(1, 8))), h.case(list(range(1, 9))), h.case([-10000, 10000]), h.case([-10000, 0, 10000]),
             h.case(list(range(-7, 8)))]
    for n in range(1, 21):
        tests.append(h.case(h.sorted_ints(rng, n, -100, 100, unique=True)))
    for _ in range(12):
        tests.append(h.case(h.sorted_ints(rng, rng.randint(2, 15), -10000, 10000, unique=True)))
    for n in (31, 32, 33, 63, 64, 100, 255, 500, 1023, 1024, 2000):
        tests.append(h.case(h.sorted_ints(rng, n, -10000, 10000, unique=True)))
    tests.append(h.stress(h.case(h.sorted_ints(rng, 10000, -10000, 10000, unique=True))))
    tests.append(h.stress(h.case(list(range(-10000, 0)))))
    tests.append(h.stress(h.case(list(range(1, 8192)))))
    return tests
