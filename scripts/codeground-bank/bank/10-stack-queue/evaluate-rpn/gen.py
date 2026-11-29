LO, HI = -2 ** 31, 2 ** 31 - 1


def div(a, b):
    q = abs(a) // abs(b)
    return q if (a < 0) == (b < 0) else -q


def apply(op, a, b):
    if op == "+":
        return a + b
    if op == "-":
        return a - b
    if op == "*":
        return a * b
    if b == 0:
        return None
    return div(a, b)


def rpn(rng, n, lo, hi, p_push=0.5, ops="+-*/"):
    """n tokens (odd) of a valid expression; every intermediate result fits in 32 bits."""
    out, st, pushes = [], [], (n + 1) // 2
    while pushes or len(st) > 1:
        if pushes and (len(st) < 2 or rng.random() < p_push):
            v = rng.randint(lo, hi)
            out.append(str(v))
            st.append(v)
            pushes -= 1
            continue
        b, a = st.pop(), st.pop()
        choices = [o for o in ops if apply(o, a, b) is not None and LO <= apply(o, a, b) <= HI]
        if not choices:
            choices = [o for o in "+-" if LO <= apply(o, a, b) <= HI]
        op = rng.choice(choices)
        out.append(op)
        st.append(apply(op, a, b))
    return out


def generate(rng, h):
    tests = [h.case(["7"]), h.case(["-200"]), h.case(["0"]), h.case(["2", "1", "+", "3", "*"]),
             h.case(["4", "13", "5", "/", "+"]),
             h.case("10 6 9 3 + -11 * / * 17 + 5 +".split()), h.case(["7", "-2", "/"]), h.case(["-7", "2", "/"]),
             h.case(["-7", "-2", "/"]), h.case(["1", "3", "/"]), h.case(["2147483647"]), h.case(["-2147483648"]),
             h.case(["-2147483648", "1", "/"]), h.case(["2147483647", "-1", "*"]), h.case(["0", "5", "-"]),
             h.case(["46341", "46340", "*"]), h.case(["-2147483647", "1", "-"])]
    for _ in range(30):
        n = rng.choice([1, 3, 5, 7, 9, 11])
        tests.append(h.case(rpn(rng, n, -20, 20, rng.choice([0.3, 0.5, 0.8]))))
    for _ in range(10):
        n = rng.randint(20, 1000) | 1
        tests.append(h.case(rpn(rng, n, -200, 200, rng.choice([0.3, 0.5, 0.7]))))
    tests.append(h.case(rpn(rng, 501, -10**6, 10**6)))
    tests.append(h.stress(h.case(rpn(rng, 9999, -200, 200, 1.0))))             # every number first: a 5000-deep stack
    tests.append(h.stress(h.case(rpn(rng, 9999, -200, 200, 0.0))))             # a long left chain
    tests.append(h.stress(h.case(rpn(rng, 9999, -200, 200, 0.5))))
    return tests
