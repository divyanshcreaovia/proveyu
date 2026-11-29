def solve(nums):
    nums = sorted(nums)
    n = len(nums)
    used = [False] * n
    cur, out = [], []

    def go():
        if len(cur) == n:
            out.append(cur[:])
            return
        for i in range(n):
            if not used[i]:
                used[i] = True
                cur.append(nums[i])
                go()
                cur.pop()
                used[i] = False

    go()
    return out
