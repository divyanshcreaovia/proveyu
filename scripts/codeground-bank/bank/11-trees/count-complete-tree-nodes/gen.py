def generate(rng, h):
    def c(n, lo=-1000, hi=1000):
        return h.case(h.random_tree(rng, n, lo, hi, shape="complete"))

    tests = [h.case(h.tree([0] * 6)), h.case(h.tree([-10000, 10000, -10000])), h.case(h.tree([7] * 15)), h.case(h.tree([7] * 16))]
    for n in range(2, 34):
        tests.append(c(n))
    for n in (63, 64, 65, 100, 127, 128, 255, 256, 511, 700, 1023, 1024, 2047, 2048, 3000, 4095, 4096):
        tests.append(c(n))
    for _ in range(8):
        tests.append(c(rng.randint(34, 20000)))
    for n in (50000, 32767, 32768, 49151):
        tests.append(h.stress(c(n)))
    return tests
