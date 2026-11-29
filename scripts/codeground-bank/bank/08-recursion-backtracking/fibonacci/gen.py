def generate(rng, h):
    ns = list(range(0, 50)) + [60, 75, 90, 100, 128, 200, 256, 300, 400, 500, 512, 600, 700, 800, 900, 997]
    seen = set(ns)
    while len(ns) < 90:
        n = rng.randint(50, 999)
        if n not in seen:
            seen.add(n)
            ns.append(n)
    tests = [h.case(n) for n in ns]
    for n in (1000, 999, 998):
        tests.append(h.stress(h.case(n)))
    return tests
