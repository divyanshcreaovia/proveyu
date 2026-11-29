def solve(nums):
    n = len(nums)
    res = [-1] * n
    st = []
    for i in range(n - 1, -1, -1):
        x = nums[i]
        while st and st[-1] >= x:
            st.pop()
        if st:
            res[i] = st[-1]
        st.append(x)
    return res
