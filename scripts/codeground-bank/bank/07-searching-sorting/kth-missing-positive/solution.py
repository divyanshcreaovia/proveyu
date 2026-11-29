def solve(arr, k):
    lo, hi = 0, len(arr)          # first index i with arr[i] - (i + 1) >= k
    while lo < hi:
        mid = (lo + hi) // 2
        if arr[mid] - (mid + 1) < k:
            lo = mid + 1
        else:
            hi = mid
    return lo + k
