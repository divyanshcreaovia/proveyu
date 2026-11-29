def generate(rng, h):
    tests = [h.case([[0]]), h.case([[1]]), h.case([[0, 0, 0], [0, 0, 0]]), h.case([[1, 1], [1, 1]]),
             h.case([[1, 0, 1], [0, 1, 0], [1, 0, 1]]), h.case([[1, 1, 1, 1, 1]]), h.case([[1], [0], [1], [1]]),
             h.case([[1, 1, 0, 0], [0, 1, 0, 1], [0, 1, 1, 1]]), h.case([[0, 1, 0], [1, 1, 1], [0, 1, 0]])]
    for _ in range(30):
        tests.append(h.case(h.grid(rng, rng.randint(1, 8), rng.randint(1, 8), rng.choice([0.2, 0.45, 0.6, 0.8]))))
    for _ in range(12):
        tests.append(h.case(h.grid(rng, rng.randint(10, 50), rng.randint(10, 50), rng.choice([0.3, 0.5, 0.6, 0.9]))))
    # a spiral-like snake of land (one long thin island)
    snake = [[1 if i % 2 == 0 or (j == 49 if i % 4 == 1 else j == 0) else 0 for j in range(50)] for i in range(50)]
    tests.append(h.case(snake))
    tests.append(h.case([[(i + j) % 2 for j in range(50)] for i in range(50)]))
    tests.append(h.stress(h.case([[1] * 50 for _ in range(50)])))
    tests.append(h.stress(h.case(h.grid(rng, 50, 50, 0.6))))
    return tests
