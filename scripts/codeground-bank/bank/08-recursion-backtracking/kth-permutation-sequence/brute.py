from itertools import islice, permutations


def solve(n, k):
    p = next(islice(permutations(range(1, n + 1)), k - 1, None))
    return "".join(map(str, p))
