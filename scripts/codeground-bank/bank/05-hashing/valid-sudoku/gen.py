def generate(rng, h):
    def solved():
        # a random valid full grid: the base pattern with shuffled digits, bands, rows inside bands, stacks, columns
        digits = list(range(1, 10))
        rng.shuffle(digits)
        rows = [b * 3 + r for b in rng.sample(range(3), 3) for r in rng.sample(range(3), 3)]
        cols = [b * 3 + c for b in rng.sample(range(3), 3) for c in rng.sample(range(3), 3)]
        return [[digits[(3 * (r % 3) + r // 3 + c) % 9] for c in cols] for r in rows]

    def holes(g, keep):
        return [[v if rng.random() < keep else 0 for v in row] for row in g]

    def conflict(g, where):
        g = [row[:] for row in g]
        r, c = rng.randrange(9), rng.randrange(9)
        if where == "row":
            r2, c2 = r, rng.choice([x for x in range(9) if x != c])
        elif where == "col":
            r2, c2 = rng.choice([x for x in range(9) if x != r]), c
        else:  # box only: another cell of the box in a different row and column
            br, bc = r // 3 * 3, c // 3 * 3
            r2 = rng.choice([x for x in range(br, br + 3) if x != r])
            c2 = rng.choice([x for x in range(bc, bc + 3) if x != c])
        d = rng.randint(1, 9)
        g[r][c] = g[r2][c2] = d
        return g

    empty = [[0] * 9 for _ in range(9)]
    tests = [h.case(empty), h.case(solved())]
    one = [row[:] for row in empty]
    one[4][4] = 9
    tests.append(h.case(one))
    for where in ("row", "col", "box"):
        tests.append(h.case(conflict(empty, where)))
    full = solved()
    full[0][0], full[0][1] = full[0][1], full[0][0]    # still a permutation in every row, broken columns
    tests.append(h.case(full))
    for _ in range(22):
        tests.append(h.case(holes(solved(), rng.choice([0.2, 0.4, 0.6, 0.9]))))
    for _ in range(24):
        g = holes(solved(), rng.choice([0.1, 0.3, 0.5]))
        tests.append(h.case(conflict(g, rng.choice(["row", "col", "box"]))))
    tests.append(h.stress(h.case(solved())))
    tests.append(h.stress(h.case(conflict(solved(), "box"))))
    return tests
