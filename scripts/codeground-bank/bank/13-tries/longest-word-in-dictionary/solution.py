def solve(words):
    good = {""}  # words whose every prefix is a word
    best = ""
    for w in sorted(set(words), key=len):
        if w[:-1] in good:
            good.add(w)
            if len(w) > len(best) or (len(w) == len(best) and w < best):
                best = w
    return best
