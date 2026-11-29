int height(TreeNode* n, int& best) {
    if (!n) return 0;
    int a = height(n->left, best), b = height(n->right, best);
    best = max(best, a + b);
    return 1 + max(a, b);
}

int solve(TreeNode* root) {
    int best = 0;
    height(root, best);
    return best;
}
