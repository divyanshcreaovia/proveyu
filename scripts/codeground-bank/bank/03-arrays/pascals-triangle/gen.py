def generate(rng, h):
    # the input is one integer 1..30: every possible input is a test (30 itself is a visible test)
    t = [h.case(n) for n in range(1, 28)]
    t.append(h.stress(h.case(28)))
    t.append(h.stress(h.case(29)))
    return t
