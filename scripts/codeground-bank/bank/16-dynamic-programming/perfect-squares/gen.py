def generate(rng, h):
    tests = [h.case(n) for n in range(1, 41)]
    # perfect squares, sums of two squares, and the numbers 4^a (8b + 7) that need four squares
    tests += [h.case(n) for n in (48, 49, 50, 60, 63, 71, 112, 448, 1792, 7168, 9604, 9801, 9997, 9409, 5000)]
    for _ in range(15):
        tests.append(h.case(rng.randint(41, 10000)))
    # the largest n: plain recursion over "which square comes first" never finishes
    for n in (9999, 9998, 9983, 9919):
        tests.append(h.stress(h.case(n)))
    return tests
