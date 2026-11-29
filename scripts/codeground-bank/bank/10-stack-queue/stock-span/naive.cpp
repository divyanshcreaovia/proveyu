vector<int> solve(vector<int>& prices) {
    int n = prices.size();
    vector<int> res(n);
    for (int i = 0; i < n; i++) {
        int j = i;
        while (j >= 0 && prices[j] <= prices[i]) j--;
        res[i] = i - j;
    }
    return res;
}
