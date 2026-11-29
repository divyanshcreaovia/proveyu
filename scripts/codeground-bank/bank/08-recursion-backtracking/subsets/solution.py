def solve(nums):
    nums = sorted(nums)
    out, cur = [], []

    def go(start):
        for i in range(start, len(nums)):
            cur.append(nums[i])
            out.append(cur[:])
            go(i + 1)
            cur.pop()

    go(0)
    return out
