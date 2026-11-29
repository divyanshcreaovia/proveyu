def roman(n):
    out = ""
    for v, sym in ((1000, "M"), (900, "CM"), (500, "D"), (400, "CD"), (100, "C"), (90, "XC"), (50, "L"), (40, "XL"), (10, "X"),
                   (9, "IX"), (5, "V"), (4, "IV"), (1, "I")):
        while n >= v:
            out += sym
            n -= v
    return out


def generate(rng, h):
    values = [1, 2, 5, 9, 10, 14, 19, 40, 44, 50, 90, 99, 100, 400, 444, 500, 900, 949, 999, 1000, 1444, 2024, 3000, 3999, 1666, 3449]
    seen = set(values)
    while len(values) < 80:
        v = rng.randint(1, 3999) if len(values) < 65 else rng.randint(1, 60)
        if v not in seen:
            seen.add(v)
            values.append(v)
    tests = [h.case(roman(v)) for v in values]
    for v in (3888, 2888, 3444, 3999 - 1000):
        tests.append(h.stress(h.case(roman(v))))
    return tests
