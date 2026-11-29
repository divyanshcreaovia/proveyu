int solve(vector<int>& height) {
    int i = 0, j = (int)height.size() - 1;
    long long best = 0;
    while (i < j) {
        long long v = (long long)min(height[i], height[j]) * (j - i);
        best = max(best, v);
        if (height[i] < height[j]) i++; else j--;
    }
    return (int)best;
}
