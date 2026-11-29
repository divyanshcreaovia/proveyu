def generate(rng, h):
    tests = [h.case([0]), h.case([100]), h.case([1]), h.case([3, 1, 5, 8]), h.case([1, 5]), h.case([0, 0, 0]),
             h.case([100, 100]), h.case([100, 100, 100]), h.case([1, 2, 3, 4, 5, 6]), h.case([6, 5, 4, 3, 2, 1]),
             h.case([7, 0, 7]), h.case([0, 100, 0]), h.case([100] * 20)]
    # small random
    for _ in range(30):
        tests.append(h.case(h.ints(rng, rng.randint(1, 8), 0, rng.choice([9, 100]))))
    # medium random
    for _ in range(10):
        tests.append(h.case(h.ints(rng, rng.randint(9, 100), 0, 100)))
    # the largest arrays: trying every burst order (n! of them) never finishes
    tests.append(h.stress(h.case(h.ints(rng, 300, 0, 100))))
    tests.append(h.stress(h.case([100] * 300)))
    tests.append(h.stress(h.case([rng.choice([0, 1, 100]) for _ in range(300)])))
    return tests
