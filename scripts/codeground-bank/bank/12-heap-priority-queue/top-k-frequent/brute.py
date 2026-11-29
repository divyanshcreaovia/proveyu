def solve(nums, k):
    vals = sorted(set(nums))
    vals.sort(key=lambda v: -nums.count(v))  # stable: equal counts keep increasing value order
    return vals[:k]
