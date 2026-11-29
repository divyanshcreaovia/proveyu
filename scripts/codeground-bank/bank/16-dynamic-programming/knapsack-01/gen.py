def generate(rng, h):
    tests = [h.case([1], [0], 1), h.case([1], [10000], 1), h.case([10000], [10000], 10000), h.case([10000], [10000], 9999),
             h.case([3, 3, 3], [5, 5, 5], 0), h.case([2, 2, 2], [1, 2, 3], 4), h.case([5, 4, 6, 3], [10, 40, 30, 50], 10),
             h.case([1, 2, 3], [6, 10, 12], 5), h.case([4, 3, 2], [5, 4, 3], 100), h.case([10, 20, 30], [60, 100, 120], 50),
             h.case([6, 5, 5], [10, 7, 7], 10)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, 12), h.ints(rng, n, 0, rng.choice([10, 100])), rng.randint(0, 40)))
    for _ in range(8):
        n = rng.randint(10, 60)
        tests.append(h.case(h.ints(rng, n, 1, 300), h.ints(rng, n, 0, 10000), rng.randint(100, 2000)))
    n, cap = 100, 10000
    # many light items: trying every subset never ends
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 400), h.ints(rng, n, 0, 10000), cap)))
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 10000), h.ints(rng, n, 0, 10000), cap)))
    w = h.ints(rng, n, 150, 250)
    tests.append(h.stress(h.case(w, [x + rng.randint(-5, 5) for x in w], cap)))
    tests.append(h.stress(h.case([100] * n, [10000] * n, cap)))
    return tests
