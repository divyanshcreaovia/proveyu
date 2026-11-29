def generate(rng, h):
    hand = [1, 2, 4, 5, 6, 9, 10, 14, 19, 40, 49, 50, 90, 99, 100, 400, 444, 500, 900, 999, 1000, 1444, 1666, 1990, 2024,
            3000, 3333, 3449]
    tests = [h.case(n) for n in hand]
    for _ in range(25):
        tests.append(h.case(rng.randint(1, 3999)))
    tests.append(h.stress(h.case(3888)))  # the longest numeral: MMMDCCCLXXXVIII
    tests.append(h.stress(h.case(3998)))
    return tests
