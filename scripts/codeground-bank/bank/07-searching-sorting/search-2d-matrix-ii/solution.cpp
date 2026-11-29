bool solve(vector<vector<int>>& matrix, int target) {
    // staircase from the bottom-left corner
    int i = (int)matrix.size() - 1, j = 0, c = (int)matrix[0].size();
    while (i >= 0 && j < c) {
        if (matrix[i][j] == target) return true;
        if (matrix[i][j] > target) i--;
        else j++;
    }
    return false;
}
