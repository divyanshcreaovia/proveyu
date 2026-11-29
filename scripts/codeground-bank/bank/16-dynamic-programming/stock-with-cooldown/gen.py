def generate(rng, h):
    tests = [h.case([0]), h.case([1000]), h.case([1, 2]), h.case([2, 1]), h.case([1, 2, 3, 0, 2]), h.case([5, 5, 5, 5]),
             h.case([1, 2, 4]), h.case([1, 4, 2, 7]), h.case([1, 3, 1, 3, 1, 3]), h.case([0, 1000, 0, 1000, 0, 1000]),
             h.case([0, 1000, 0, 0, 1000]), h.case([6, 1, 3, 2, 4, 7]), h.case(list(range(10, 0, -1))),
             h.case(list(range(0, 1001, 50)))]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([5, 20, 1000]))))
    for _ in range(10):
        n = rng.randint(30, 300)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, 1000]))))
    # the longest price lists: the buy / sell / wait recursion branches every day
    n = 5000
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 1000))))
    tests.append(h.stress(h.case([0 if i % 3 == 0 else 1000 for i in range(n)])))
    tests.append(h.stress(h.case([(i * 37) % 1001 for i in range(n)])))
    tests.append(h.stress(h.case([500] * n)))
    return tests
