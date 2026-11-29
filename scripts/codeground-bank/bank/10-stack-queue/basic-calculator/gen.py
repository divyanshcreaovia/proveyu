def expr(rng, length, maxv, p_open, p_unary, p_close, p_space, max_depth=1000):
    """A random valid expression of about `length` characters (built without recursion)."""
    toks, size, depth, start = [], 0, 0, True
    while True:
        # a term
        if start and rng.random() < p_unary:
            toks.append("-")
        if depth < max_depth and size < length and rng.random() < p_open:
            toks.append("(")
            depth += 1
            size += 2
            start = True
            continue
        v = str(rng.randint(0, maxv))
        toks.append(v)
        size += len(v) + 1
        start = False
        while depth and (size >= length or rng.random() < p_close):
            toks.append(")")
            depth -= 1
        if size >= length and depth == 0:
            break
        toks.append(rng.choice("+-"))  # a binary operator: no unary minus right after it
    out = toks[0]
    for t in toks[1:]:
        if rng.random() < p_space:
            out += " " * rng.choice([1, 1, 1, 2, 5])
        out += t
    return out


def fitting(rng, limit, *a):
    """expr() shrunk until the text has at most `limit` characters."""
    n = limit
    while True:
        e = expr(rng, n, *a)
        if len(e) <= limit:
            return e
        n = n * 9 // 10


def generate(rng, h):
    tests = [h.case("0"), h.case("7"), h.case("-7"), h.case("(7)"), h.case("-(7)"), h.case("((((5))))"), h.case("1-1"),
             h.case("- 3 + 4"), h.case("2147483647"), h.case("-2147483647 - 1"), h.case("1 - 2147483647"),
             h.case("(2147483647)"), h.case("-(-(-(2)))"), h.case("(-1)-(-1)"), h.case("1-(2-(3-(4-(5))))"),
             h.case("12 + 3 - 45 + (6 - 78) - (-9)"), h.case("(  1+2  )"), h.case("- (3 + (4 - 5))"),
             h.case("(1)-(1)+(1)"), h.case("0-0-0")]
    for _ in range(30):
        tests.append(h.case(expr(rng, rng.randint(1, 30), rng.choice([9, 100, 10**4]), rng.choice([0.1, 0.3]),
                                 rng.choice([0, 0.3, 0.6]), rng.choice([0.3, 0.6]), rng.choice([0, 0.3, 1]))))
    for _ in range(8):
        tests.append(h.case(fitting(rng, rng.randint(200, 5000), rng.choice([9, 10**4]), 0.3, 0.3, 0.4, 0.3)))
    N = 3 * 10**5
    tests.append(h.stress(h.case(fitting(rng, N, 9999, 0.2, 0.3, 0.3, 0.2))))
    tests.append(h.stress(h.case(fitting(rng, N, 99, 0.95, 0.5, 0.002, 0.0))))              # nesting up to 1000 deep
    tests.append(h.stress(h.case(fitting(rng, N, 9, 0.5, 0.0, 1.0, 0.0))))                  # many small "(d)" pairs
    tests.append(h.stress(h.case(fitting(rng, N, 9999, 0.0, 0.5, 0.0, 0.5))))               # no parentheses, many spaces
    pairs = "".join(rng.choice("+-") + "(" + str(rng.randint(0, 9)) + ")" for _ in range(74999))
    tests.append(h.stress(h.case("(7)" + pairs)))                                        # 75000 pairs side by side
    return tests
