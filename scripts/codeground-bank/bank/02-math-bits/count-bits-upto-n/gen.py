def generate(rng, h):
    tests = [h.case(n) for n in range(3, 31) if n not in (5, 8, 16)]
    tests += [h.case(n) for n in (63, 64, 127, 128, 255, 256, 1000, 1023, 1024)]
    for _ in range(12):
        tests.append(h.case(rng.randint(32, 20000)))
    for n in (20000, 19999, 16384):
        tests.append(h.stress(h.case(n)))
    return tests
