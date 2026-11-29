def generate(rng, h):
    tests = [h.case("*"), h.case("("), h.case(")"), h.case("()"), h.case(")("), h.case("(*)"), h.case("(*))"), h.case("*)"),
             h.case("(*"), h.case("**"), h.case(")*"), h.case("*("), h.case("((*"), h.case("(((**"), h.case("(((***"),
             h.case("((()))"), h.case("(()"), h.case("*" * 100), h.case("(" * 50 + "*" * 50), h.case("(" * 51 + "*" * 49)]
    for _ in range(45):
        n = rng.randint(1, 14)
        tests.append(h.case(h.word(rng, n, rng.choice(["()*", "(()*", "())*", "()**"]))))
    for _ in range(8):
        n = rng.randint(30, 100)
        # a balanced string with some characters turned into stars, sometimes broken by one change
        s, depth = [], 0
        while len(s) < n:
            if depth and (rng.random() < 0.5 or depth + len(s) >= n):
                s.append(")")
                depth -= 1
            else:
                s.append("(")
                depth += 1
        s = s[:n]
        for i in range(n):
            if rng.random() < 0.25:
                s[i] = "*"
        if rng.random() < 0.5:
            s[rng.randrange(n)] = rng.choice("()")
        tests.append(h.case("".join(s)))
    tests.append(h.stress(h.case("(" * 50 + ")" * 49 + "*")))
    tests.append(h.stress(h.case("*" * 49 + ")" * 51)))
    tests.append(h.stress(h.case("(*" * 25 + "*)" * 25)))
    return tests
