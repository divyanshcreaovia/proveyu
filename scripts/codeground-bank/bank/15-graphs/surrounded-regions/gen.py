def board(rng, r, c, p):
    return ["".join("O" if rng.random() < p else "X" for _ in range(c)) for _ in range(r)]


def snake(r, c, gap_to_border):
    # an O snake inside an X frame; optionally its end touches the border
    g = [["X"] * c for _ in range(r)]
    for i in range(1, r - 1):
        if i % 2 == 1:
            for j in range(1, c - 1):
                g[i][j] = "O"
        else:
            g[i][c - 2 if i % 4 == 2 else 1] = "O"
    if gap_to_border:
        g[r - 2][0] = "O"
        g[r - 2][1] = "O"
    return ["".join(row) for row in g]


def generate(rng, h):
    tests = [h.case(["X"]), h.case(["O"]), h.case(["XXX", "XOX", "XXX"]), h.case(["OOO", "OOO", "OOO"]),
             h.case(["XXXX", "XOOX", "XXOX", "XOXX"]), h.case(["XXXX", "XOOX", "XOOX", "XXXX"]), h.case(["OXO", "XOX", "OXO"]),
             h.case(["XXXXX", "XOXOX", "XXOXX", "XOXOX", "XXXXX"]), h.case(snake(7, 9, False)), h.case(snake(7, 9, True))]
    for _ in range(26):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        tests.append(h.case(board(rng, r, c, rng.choice([0.3, 0.5, 0.7]))))
    for _ in range(10):
        r, c = rng.randint(10, 40), rng.randint(10, 40)
        tests.append(h.case(board(rng, r, c, rng.choice([0.4, 0.55, 0.65]))))
    n = 200
    # one huge region surrounded by X: everything inside is captured
    tests.append(h.stress(h.case(["X" * n] + ["X" + "O" * (n - 2) + "X" for _ in range(n - 2)] + ["X" * n])))
    tests.append(h.stress(h.case(snake(n, n, True))))
    tests.append(h.stress(h.case(["O" * n for _ in range(n)])))
    tests.append(h.stress(h.case(board(rng, n, n, 0.6))))
    return tests
