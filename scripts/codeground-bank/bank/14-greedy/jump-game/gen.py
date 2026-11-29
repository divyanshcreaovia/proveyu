def generate(rng, h):
    tests = [h.case([0]), h.case([5]), h.case([1, 0]), h.case([0, 1]), h.case([1, 1, 1]), h.case([3, 2, 1, 0, 4]),
             h.case([2, 0, 0]), h.case([1, 0, 1]), h.case([4, 0, 0, 0, 1]), h.case([1, 2, 0, 0, 1]), h.case([2, 5, 0, 0]),
             h.case([10**5, 0, 0]), h.case([0, 0, 0, 0])]
    for _ in range(45):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([1, 2, 3, 5]))))
    for _ in range(8):
        n = rng.randint(100, 3000)
        a = rng.choices([0, 1, 2, 3], weights=(2, 5, 2, 1), k=n)
        tests.append(h.case(a))
    N = 10**5
    tests.append(h.stress(h.case([1] * N)))
    tests.append(h.stress(h.case([1] * (N - 2) + [0, 0])))
    a = [1] * N
    for i in range(0, N - 3, 3):
        a[i], a[i + 1], a[i + 2] = 3, 1, 1
    a[N - 2] = 0
    tests.append(h.stress(h.case(a)))
    return tests
