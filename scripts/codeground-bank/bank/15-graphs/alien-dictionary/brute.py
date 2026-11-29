from itertools import permutations


def solve(words):
    letters = sorted(set("".join(words)))
    if len(letters) > 8:
        raise ValueError("brute force is for small alphabets")
    for order in permutations(letters):  # in alphabetical order: the first one that works is the smallest
        rank = {c: i for i, c in enumerate(order)}
        keys = [[rank[c] for c in w] for w in words]
        if all(keys[i] <= keys[i + 1] for i in range(len(keys) - 1)):
            return "".join(order)
    return ""
