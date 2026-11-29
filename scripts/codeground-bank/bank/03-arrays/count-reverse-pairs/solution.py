from bisect import bisect_right


def solve(nums):
    def rec(a):
        # returns (a sorted, reverse pairs inside a)
        if len(a) < 2:
            return a, 0
        mid = len(a) // 2
        left, cl = rec(a[:mid])
        right, cr = rec(a[mid:])
        cross = 0
        for x in left:  # later values r with x > 2r, i.e. r <= (x - 1) // 2
            cross += bisect_right(right, (x - 1) // 2)
        return sorted(left + right), cl + cr + cross

    return rec(list(nums))[1]
