int count_good(TreeNode* node, int best) {
    if (!node) return 0;
    int here = node->val >= best ? 1 : 0;
    best = max(best, node->val);
    return here + count_good(node->left, best) + count_good(node->right, best);
}

int solve(TreeNode* root) {
    return count_good(root, INT_MIN);
}
