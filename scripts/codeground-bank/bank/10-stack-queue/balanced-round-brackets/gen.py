def _balanced(rng, n):
    # a random balanced sequence of n / 2 pairs
    out, open_, left = [], 0, n // 2
    while left or open_:
        if left and (open_ == 0 or rng.random() < 0.5):
            out.append("(")
            open_ += 1
            left -= 1
        else:
            out.append(")")
            open_ -= 1
    return "".join(out)


def _break(rng, s):
    s = list(s)
    k = rng.randrange(3)
    i = rng.randrange(len(s))
    if k == 0:
        s[i] = "(" if s[i] == ")" else ")"
    elif k == 1:
        del s[i]
    else:
        j = rng.randrange(len(s))
        s[i], s[j] = s[j], s[i]
    return "".join(s) or "("


def generate(rng, h):
    tests = [h.case(s) for s in ["(", ")", "))", "((", "()()", "(())", ")()(", "())", "(()))(", "()" * 5 + ")",
                                 "(" * 6 + ")" * 6, "(" * 6 + ")" * 5]]
    for _ in range(26):
        s = _balanced(rng, 2 * rng.randint(1, 8))
        tests.append(h.case(s if rng.random() < 0.5 else _break(rng, s)))
    for _ in range(8):
        tests.append(h.case("".join(rng.choice("()") for _ in range(rng.randint(1, 14)))))
    for _ in range(8):
        s = _balanced(rng, 2 * rng.randint(100, 5000))
        tests.append(h.case(s if rng.random() < 0.5 else _break(rng, s)))
    n = 10 ** 5
    tests.append(h.stress(h.case("(" * (n // 2) + ")" * (n // 2))))
    tests.append(h.stress(h.case("(" * (n // 2) + ")" * (n // 2 - 1) + "(")))
    tests.append(h.stress(h.case(_balanced(rng, n))))
    tests.append(h.stress(h.case(")" + "(" * (n - 2) + ")")))
    return tests
