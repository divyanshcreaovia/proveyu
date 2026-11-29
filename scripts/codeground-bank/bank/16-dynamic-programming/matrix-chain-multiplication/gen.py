def generate(rng, h):
    tests = [h.case([1, 1]), h.case([100, 100]), h.case([1, 1, 1]), h.case([100, 100, 100]), h.case([100, 1, 100]),
             h.case([1, 100, 1]), h.case([1, 2, 3, 4]), h.case([4, 3, 2, 1]), h.case([30, 35, 15, 5, 10, 20, 25]),
             h.case([2, 2, 2, 2, 2]), h.case([100, 1, 100, 1, 100]), h.case([5, 10, 3, 12, 5, 50, 6])]
    # small random
    for _ in range(30):
        n = rng.randint(2, 9)
        tests.append(h.case(h.ints(rng, n, 1, 100)))
    for _ in range(5):
        tests.append(h.case(h.ints(rng, rng.randint(10, 11), 1, 30)))
    # medium random
    for _ in range(6):
        tests.append(h.case(h.ints(rng, rng.randint(20, 70), 1, 100)))
    # the largest chains: trying every parenthesization (Catalan many) never finishes
    tests.append(h.stress(h.case(h.ints(rng, 100, 1, 100))))
    tests.append(h.stress(h.case([100] * 100)))
    tests.append(h.stress(h.case([100 - i for i in range(100)])))
    tests.append(h.stress(h.case([1 if i % 2 else 100 for i in range(100)])))
    return tests
