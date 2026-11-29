def generate(rng, h):
    def people(n, p, celeb=None, spoil=None):
        """Random "knows" matrix; celeb: make this person a celebrity; spoil: then break it ('knows' or 'unknown')."""
        m = [[1 if i != j and rng.random() < p else 0 for j in range(n)] for i in range(n)]
        if celeb is not None:
            for i in range(n):
                m[i][celeb] = 1 if i != celeb else 0
                m[celeb][i] = 0
            others = [i for i in range(n) if i != celeb]
            if spoil == "knows" and others:
                m[celeb][rng.choice(others)] = 1
            elif spoil == "unknown" and others:
                m[rng.choice(others)][celeb] = 0
        return m

    tests = [h.case([[0]]), h.case([[0, 0], [0, 0]]), h.case([[0, 1], [1, 0]]), h.case([[0, 1, 1], [0, 0, 0], [0, 1, 0]]),
             h.case([[0, 1, 0], [0, 0, 1], [1, 0, 0]]), h.case([[0, 1, 1], [1, 0, 1], [0, 0, 0]]),
             h.case([[0, 0, 0], [1, 0, 0], [1, 0, 0]]), h.case([[0, 0, 0], [1, 0, 0], [0, 0, 0]]),
             h.case([[0, 1, 1, 1], [1, 0, 1, 1], [1, 1, 0, 1], [1, 1, 1, 0]]), h.case([[0] * 4 for _ in range(4)])]
    for _ in range(36):
        n = rng.randint(2, 10)
        kind = rng.randrange(4)
        c = rng.randrange(n)
        tests.append(h.case(people(n, rng.choice([0.2, 0.5, 0.8]), None if kind == 0 else c,
                                   [None, None, "knows", "unknown"][kind])))
    for _ in range(8):
        n = rng.randint(30, 120)
        kind = rng.randrange(4)
        tests.append(h.case(people(n, rng.choice([0.3, 0.7]), None if kind == 0 else rng.randrange(n),
                                   [None, None, "knows", "unknown"][kind])))
    n = 500
    tests.append(h.stress(h.case(people(n, 0.5, n - 1))))
    tests.append(h.stress(h.case(people(n, 0.9, 0, "unknown"))))
    tests.append(h.stress(h.case(people(n, 0.5, n // 2, "knows"))))
    return tests
