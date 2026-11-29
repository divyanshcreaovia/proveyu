def generate(rng, h):
    tests = [h.case([[0]]), h.case([[100]]), h.case([[1, 2, 3, 4, 5]]), h.case([[1], [2], [3], [4]]),
             h.case([[100] * 6] * 4), h.case([[0] * 5] * 5), h.case([[1, 100, 100], [1, 100, 100], [1, 1, 1]]),
             h.case([[1, 1, 1], [100, 100, 1], [100, 100, 1]]), h.case([[5, 9], [1, 3]]),
             h.case([[1, 100, 1, 1, 1], [1, 100, 1, 100, 1], [1, 1, 1, 100, 1]])]
    for _ in range(25):
        r, c = rng.randint(1, 6), rng.randint(1, 6)
        tests.append(h.case(h.matrix(rng, r, c, 0, rng.choice([9, 100]))))
    for _ in range(8):
        r, c = rng.randint(1, 60), rng.randint(1, 60)
        tests.append(h.case(h.matrix(rng, r, c, 0, 100)))
    tests.append(h.stress(h.case(h.matrix(rng, 200, 200, 0, 100))))
    tests.append(h.stress(h.case([[100] * 200 for _ in range(200)])))
    # a winding cheap corridor: the greedy "smaller neighbour" choice walks into the expensive part
    snake = [[100] * 200 for _ in range(200)]
    for r in range(200):
        for c in range(200):
            if r % 4 == 0 or (r % 4 == 1 and (r // 4) % 2 == 0 and c == 199) or (r % 4 == 3 and (r // 4) % 2 == 0 and c == 199):
                snake[r][c] = rng.randint(0, 3)
    tests.append(h.stress(h.case(snake)))
    return tests
