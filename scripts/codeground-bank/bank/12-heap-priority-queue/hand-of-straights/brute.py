def solve(hand, groupSize):
    cards = sorted(hand)
    while cards:
        start = cards[0]
        for w in range(start, start + groupSize):
            if w not in cards:
                return False
            cards.remove(w)
    return True
