def make(rng, n, missing, order="random"):
    nums = [v for v in range(n + 1) if v != missing]
    if order == "random":
        rng.shuffle(nums)
    elif order == "desc":
        nums.reverse()
    return nums


def generate(rng, h):
    tests = [h.case([0, 2]), h.case([1, 0]), h.case([2, 1]), h.case([0, 1, 2, 3]), h.case([4, 3, 2, 1]),
             h.case([3, 2, 1, 0]), h.case([1, 2, 3, 4, 5]), h.case(make(rng, 10, 5, "desc")), h.case(make(rng, 9, 0, "asc"))]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(make(rng, n, rng.randint(0, n))))
    for _ in range(12):
        n = rng.randint(11, 2000)
        tests.append(h.case(make(rng, n, rng.choice([0, n, rng.randint(0, n)]))))
    tests.append(h.stress(h.case(make(rng, 10**5, 0))))
    tests.append(h.stress(h.case(make(rng, 10**5, rng.randint(1, 10**5 - 1)))))
    tests.append(h.stress(h.case(make(rng, 99999, 99999, "desc"))))
    return tests
