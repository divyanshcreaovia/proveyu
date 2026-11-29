def generate(rng, h):
    M = 10 ** 4
    N = 10 ** 5
    T = 10 ** 9
    tests = [h.case(1, [1]), h.case(2, [1]), h.case(7, [2, 3, 1, 2, 4, 3]), h.case(4, [1, 4, 4]), h.case(11, [1, 1, 1, 1, 1, 1, 1, 1]),
             h.case(15, [1, 2, 3, 4, 5]), h.case(16, [1, 2, 3, 4, 5]), h.case(T, [M] * 10), h.case(5, [1, 1, 1, 1, 5]),
             h.case(5, [5, 1, 1, 1, 1]), h.case(M, [M]), h.case(6, [3, 3]), h.case(3, [1, 1, 1])]
    for _ in range(30):
        n = rng.randint(1, 10)
        nums = h.ints(rng, n, 1, rng.choice([5, 20, M]))
        tests.append(h.case(rng.randint(1, sum(nums) + 5), nums))
    for _ in range(10):
        n = rng.randint(100, 600)
        nums = h.ints(rng, n, 1, M)
        tests.append(h.case(rng.randint(1, sum(nums) + 10), nums))
    big = h.ints(rng, N, 1, M)
    tests.append(h.stress(h.case(T, big)))                       # no subarray is enough
    tests.append(h.stress(h.case(sum(big) - M, big)))            # almost the whole array
    tests.append(h.stress(h.case(9999 * N, [9999] * N)))          # exactly the whole array
    tests.append(h.stress(h.case(N // 2, [1] * N)))
    return tests
