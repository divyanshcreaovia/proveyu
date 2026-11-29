def generate(rng, h):
    tests = [h.case(d) for d in "23456789"]
    tests += [h.case(d) for d in ["23", "79", "97", "22", "99", "234567", "987654", "222222", "232323"]]
    seen = set()
    while len(seen) < 32:
        seen.add(h.word(rng, rng.randint(2, 5), "23456789"))
    tests += [h.case(d) for d in sorted(seen)]
    tests.append(h.stress(h.case("999999")))   # 4^6 = 4096 strings, the most possible
    tests.append(h.stress(h.case("777999")))
    tests.append(h.stress(h.case("797979")))
    return tests
