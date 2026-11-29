def solve(prices):
    res = []
    st = []  # days with a price higher than every later day so far
    for i, p in enumerate(prices):
        while st and prices[st[-1]] <= p:
            st.pop()
        res.append(i - st[-1] if st else i + 1)
        st.append(i)
    return res
