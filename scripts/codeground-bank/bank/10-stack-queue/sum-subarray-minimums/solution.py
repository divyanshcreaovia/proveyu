def solve(arr):
    MOD = 10**9 + 7
    n = len(arr)
    left = [0] * n   # i - (index of the previous strictly smaller value)
    right = [0] * n  # (index of the next smaller-or-equal value) - i
    st = []
    for i in range(n):
        while st and arr[st[-1]] >= arr[i]:
            right[st.pop()] = i
        left[i] = i - st[-1] if st else i + 1
        st.append(i)
    for j in st:
        right[j] = n
    total = 0
    for i in range(n):
        total += arr[i] * left[i] * (right[i] - i)
    return total % MOD
