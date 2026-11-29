def solve(nums):
    nums = sorted(nums)
    n = len(nums)
    used = [False] * n
    cur = []
    out = []

    def go():
        if len(cur) == n:
            out.append(cur[:])
            return
        for i in range(n):
            if used[i] or (i > 0 and nums[i] == nums[i - 1] and not used[i - 1]):
                continue
            used[i] = True
            cur.append(nums[i])
            go()
            cur.pop()
            used[i] = False

    go()
    return out
