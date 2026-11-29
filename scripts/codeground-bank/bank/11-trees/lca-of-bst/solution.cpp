int solve(TreeNode* root, int p, int q) {
    if (p < root->val && q < root->val) return solve(root->left, p, q);
    if (p > root->val && q > root->val) return solve(root->right, p, q);
    return root->val;
}
