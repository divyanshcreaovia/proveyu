def balanced(rng, pairs, p_open=0.5):
    out, opened, depth = [], 0, 0
    while opened < pairs or depth > 0:
        if opened < pairs and (depth == 0 or rng.random() < p_open):
            out.append("(")
            opened += 1
            depth += 1
        else:
            out.append(")")
            depth -= 1
    return "".join(out)


def generate(rng, h):
    tests = ["()", "(())", "()()", "(()())", "(())(())", "((()))", "()(())", "(()())(())(()(()))", "(((())))()", "()()()()()()",
             "(()(()))"]
    tests = [h.case(s) for s in tests]
    seen = set(tests)
    while len(tests) < 47:
        t = h.case(balanced(rng, rng.randint(2, 7), rng.choice([0.3, 0.5, 0.7])))
        if t not in seen:
            seen.add(t)
            tests.append(t)
    for _ in range(10):
        tests.append(h.case(balanced(rng, rng.randint(50, 2000), rng.choice([0.3, 0.5, 0.7]))))
    tests.append(h.stress(h.case("(" * 50000 + ")" * 50000)))
    tests.append(h.stress(h.case("()" * 50000)))
    tests.append(h.stress(h.case(balanced(rng, 50000, 0.5))))
    tests.append(h.stress(h.case("(()())" * 16666 + "()()")))
    return tests
