from math import factorial


def paths(m, n):
    return factorial(m + n - 2) // (factorial(m - 1) * factorial(n - 1))


def generate(rng, h):
    cap = 2 * 10 ** 9
    tests = [h.case(1, 100), h.case(100, 1), h.case(2, 100), h.case(100, 2), h.case(3, 100), h.case(100, 3),
             h.case(1, 2), h.case(2, 1), h.case(4, 4), h.case(5, 5), h.case(12, 12), h.case(15, 15), h.case(9, 17)]
    big = [(m, n) for m in range(1, 101) for n in range(1, 101) if paths(m, n) <= cap]
    near = [mn for mn in big if paths(*mn) > 10 ** 8]
    small = [(m, n) for m, n in big if m <= 8 and n <= 8]
    for _ in range(25):
        tests.append(h.case(*rng.choice(small)))
    for _ in range(25):
        tests.append(h.case(*rng.choice(big)))
    for _ in range(6):
        tests.append(h.case(*rng.choice(near)))
    # the largest answers: about 10^9 paths, which a plain recursion counts one by one
    best = sorted(big, key=lambda mn: -paths(*mn))
    for mn in [(17, 17), (18, 17), (17, 18)] + best[:1]:
        tests.append(h.stress(h.case(*mn)))
    return tests
