def generate(rng, h):
    tests = [h.case([0]), h.case([1000]), h.case([1, 2]), h.case([2, 1]), h.case([5, 5]), h.case([2, 3, 2]),
             h.case([1, 2, 3, 1]), h.case([1, 2, 3]), h.case([0, 0, 0, 0]), h.case([1000] * 7), h.case([1000] * 8),
             h.case([10, 1, 1, 10]), h.case([10, 1, 1, 1, 10]), h.case([5, 1, 1, 5, 1, 1, 5]), h.case([200, 3, 140, 20, 10])]
    for _ in range(30):
        tests.append(h.case(h.ints(rng, rng.randint(1, 12), 0, rng.choice([5, 100, 1000]))))
    for _ in range(6):
        tests.append(h.case(h.ints(rng, rng.randint(13, 99), 0, 1000)))
    # n = 100: trying every choice of houses never ends
    tests.append(h.stress(h.case(h.ints(rng, 100, 0, 1000))))
    tests.append(h.stress(h.case([1000] * 100)))
    tests.append(h.stress(h.case([1000] + h.ints(rng, 98, 0, 1000) + [1000])))
    tests.append(h.stress(h.case(h.ints(rng, 99, 990, 1000))))
    return tests
