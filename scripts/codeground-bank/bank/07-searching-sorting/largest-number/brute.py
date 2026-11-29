from itertools import permutations


def solve(nums):
    if len(nums) <= 8:
        return str(max(int("".join(map(str, p))) for p in permutations(nums)))
    # longer inputs: swap neighbours while that makes the whole number larger
    s = [str(x) for x in nums]
    changed = True
    while changed:
        changed = False
        for i in range(len(s) - 1):
            t = s[:i] + [s[i + 1], s[i]] + s[i + 2:]
            if int("".join(t)) > int("".join(s)):
                s, changed = t, True
    return str(int("".join(s)))
