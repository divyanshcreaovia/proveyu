def solve(nums, k):
    def at_most(m):
        if m <= 0:
            return 0
        cnt = {}
        left = 0
        total = 0
        for right, x in enumerate(nums):
            cnt[x] = cnt.get(x, 0) + 1
            while len(cnt) > m:
                y = nums[left]
                cnt[y] -= 1
                if cnt[y] == 0:
                    del cnt[y]
                left += 1
            total += right - left + 1
        return total
    return at_most(k) - at_most(k - 1)
