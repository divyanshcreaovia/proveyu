def generate(rng, h):
    N = 10 ** 5
    tests = [h.case([0]), h.case([0, 0]), h.case([1, 0]), h.case([1, 2, 1]), h.case([0, 1, 2, 2]), h.case([1, 2, 3, 2, 2]),
             h.case([3, 3, 3, 1, 2, 1, 1, 2, 3, 3, 4]), h.case([0, 1, 2, 3, 4]), h.case([4, 4, 4, 4, 4]), h.case([0, 1, 0, 1, 0, 1]),
             h.case([2, 0, 1, 0, 1, 2, 2, 2]), h.case([1, 1, 2, 2, 3, 3, 3, 3])]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, min(n - 1, rng.randint(1, 4)))))
    for _ in range(10):
        n = rng.randint(100, 300)
        t = rng.randint(2, min(n - 1, 8))
        arr, cur = [], rng.randint(0, t)
        while len(arr) < n:
            if rng.random() < 0.3:
                cur = rng.randint(0, t)
            arr.append(cur)
        tests.append(h.case(arr))
    tests.append(h.stress(h.case(h.ints(rng, N, 0, 1))))
    tests.append(h.stress(h.case([7] * N)))
    tests.append(h.stress(h.case(h.ints(rng, N, 0, N - 1))))
    tests.append(h.stress(h.case([0] + [rng.randint(1, 2) for _ in range(N - 2)] + [3])))
    return tests
