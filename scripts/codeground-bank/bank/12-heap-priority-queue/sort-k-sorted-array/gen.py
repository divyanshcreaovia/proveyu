def generate(rng, h):
    M = 10**4

    def nearly(n, k, lo, hi, how="shuffle"):
        a = h.sorted_ints(rng, n, lo, hi)
        for s in range(0, n, k + 1):  # rearranging inside blocks of k + 1 moves nothing more than k places
            block = a[s:s + k + 1]
            if how == "reverse":
                block.reverse()
            else:
                rng.shuffle(block)
            a[s:s + k + 1] = block
        return h.case(a, k)

    tests = [h.case([5], 0), h.case([M, -M], 1), h.case([-M, M], 0), h.case([-M, M], 1), h.case([3, 3, 3, 3], 2),
             h.case([2, 1, 4, 3, 6, 5], 1), h.case([5, 4, 3, 2, 1], 4), h.case([1, 2, 3, 4, 5], 4),
             h.case([6, 5, 3, 2, 8, 10, 9], 3), h.case([10, 9, 8, 7, 4, 70, 60, 50], 4)]
    for _ in range(26):
        n = rng.randint(1, 10)
        tests.append(nearly(n, rng.randint(0, n - 1), -rng.choice([5, M]), rng.choice([5, M]), rng.choice(["shuffle", "reverse"])))
    for _ in range(12):
        n = rng.randint(100, 2000)
        tests.append(nearly(n, rng.choice([0, 1, 5, 50, n - 1]), -M, M, rng.choice(["shuffle", "reverse"])))
    n = 10**5
    tests.append(h.stress(nearly(n, n - 1, -M, M, "reverse")))
    tests.append(h.stress(nearly(n, 3 * 10**4, 0, 99, "reverse")))
    tests.append(h.stress(nearly(n, 10, 0, 99, "shuffle")))
    return tests
