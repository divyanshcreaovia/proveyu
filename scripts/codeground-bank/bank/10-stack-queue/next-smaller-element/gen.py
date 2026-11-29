def generate(rng, h):
    B = 10**9
    tests = [h.case([1]), h.case([5, 5, 5]), h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([B, -B]),
             h.case([-B, -B, -B]), h.case([B, B - 1, B]), h.case([-B, B]), h.case([3, 1, 2, 1, 3]),
             h.case([2, 1]), h.case([1, 2]), h.case([4, 4, 3, 4, 4, 3])]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, rng.choice([-5, -100, -B]), rng.choice([5, 100, B]))))
    for _ in range(8):
        n = rng.randint(50, 2000)
        tests.append(h.case(h.ints(rng, n, -B, B)))
    tests.append(h.case(sorted(h.ints(rng, 3000, -B, B))))
    tests.append(h.case(sorted(h.ints(rng, 3000, -B, B), reverse=True)))
    n = 10**5
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, 0, 9)))))           # non-decreasing: a naive scan goes to the end
    tests.append(h.stress(h.case(h.ints(rng, n, -9, 9))))
    tests.append(h.stress(h.case([rng.randint(0, 9) if i % 2 else 99 - i * 90 // n for i in range(n)])))
    tests.append(h.stress(h.case(h.ints(rng, 2 * 10**4, -B, B))))
    return tests
