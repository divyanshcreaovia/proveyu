def generate(rng, h):
    B = 10**9

    def hand(groups, g, lo, hi, broken=False):
        cards = []
        for _ in range(groups):
            s = rng.randint(lo, hi - g + 1)
            cards += list(range(s, s + g))
        rng.shuffle(cards)
        if broken and cards:
            i = rng.randrange(len(cards))
            cards[i] = min(hi, max(lo, cards[i] + rng.choice([-1, 1]) * rng.randint(1, 3)))
        return cards

    tests = [h.case([5], 1), h.case([5], 1), h.case([B], 1), h.case([0, B], 2), h.case([B - 1, B], 2), h.case([0, 1, 2], 3),
             h.case([1, 2, 3, 6, 2, 3, 4, 7, 8], 3), h.case([1, 2, 3, 4, 5], 4), h.case([1, 1, 2, 2, 3, 3], 3),
             h.case([1, 1, 2, 2, 3, 3], 2), h.case([1, 2, 4, 5], 2), h.case([3, 2, 1, 2, 3, 4, 3, 4, 5, 9, 10, 11], 3),
             h.case([7, 7, 7, 7], 1), h.case([7, 7, 7, 7], 2), h.case([1, 1, 2, 3], 2)]
    for _ in range(26):
        g = rng.randint(1, 4)
        groups = rng.randint(1, max(1, 10 // g))
        cards = hand(groups, g, 0, rng.choice([8, 20, B]), rng.random() < 0.4)
        if rng.random() < 0.15 and len(cards) > 1:
            cards.pop()
        tests.append(h.case(cards, g))
    for _ in range(12):
        g = rng.choice([2, 3, 10, 50])
        tests.append(h.case(hand(rng.randint(5, 2000 // g), g, 0, rng.choice([100, 10**5, B]), rng.random() < 0.4), g))
    n = 5 * 10**4
    tests.append(h.stress(h.case(hand(n // 5, 5, 0, B), 5)))
    tests.append(h.stress(h.case(hand(n // 1000, 1000, 0, 10**5, True), 1000)))
    tests.append(h.stress(h.case(hand(n // 2, 2, 0, 1000), 2)))
    return tests
