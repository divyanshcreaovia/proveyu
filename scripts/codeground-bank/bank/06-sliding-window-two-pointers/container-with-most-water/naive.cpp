int solve(vector<int>& height) {
    int n = height.size();
    long long best = 0;
    for (int i = 0; i < n; i++)
        for (int j = i + 1; j < n; j++)
            best = max(best, (long long)min(height[i], height[j]) * (j - i));
    return (int)best;
}
