def generate(rng, h):
    tests = [h.case([5]), h.case([10]), h.case([5, 10]), h.case([5, 20]), h.case([5, 5, 20]), h.case([5, 5, 5, 20]),
             h.case([5, 10, 20]), h.case([5, 5, 10, 10, 20]), h.case([5, 5, 5, 10, 20]), h.case([5, 10, 5, 20, 5, 5, 5, 20]),
             h.case([5, 5, 5, 5, 20, 20]), h.case([5, 10, 5, 10, 5, 10, 20]), h.case([5, 5, 10, 20, 5, 5, 5, 20]),
             h.case([5, 5, 5, 10, 10, 20, 20])]
    for _ in range(45):
        n = rng.randint(1, 12)
        w = rng.choice([(6, 2, 1), (3, 2, 1), (2, 1, 1)])
        tests.append(h.case(rng.choices([5, 10, 20], weights=w, k=n)))
    for _ in range(8):
        n = rng.randint(100, 5000)
        tests.append(h.case([5] * 3 + rng.choices([5, 10, 20], weights=(6, 3, 2), k=n)))
    N = 10**5
    # always enough change, but a careless "three 5s first" for 20 runs out at the very end
    t = [5] * (N // 4) + [10] * (N // 4)
    while len(t) < N - 2:
        t += [5, 20]
    tests.append(h.stress(h.case(t[:N])))
    tests.append(h.stress(h.case([5] * (N - 1) + [20])))
    tests.append(h.stress(h.case([5, 10] * (N // 2 - 1) + [20, 20])))
    return tests
