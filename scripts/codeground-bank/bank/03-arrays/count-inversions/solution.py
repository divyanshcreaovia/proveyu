from bisect import bisect_right


def solve(nums):
    def rec(a):
        # returns (a sorted, inversions inside a)
        if len(a) < 2:
            return a, 0
        mid = len(a) // 2
        left, cl = rec(a[:mid])
        right, cr = rec(a[mid:])
        m = len(left)
        cross = 0
        for x in right:  # earlier elements larger than x
            cross += m - bisect_right(left, x)
        return sorted(left + right), cl + cr + cross

    return rec(list(nums))[1]
