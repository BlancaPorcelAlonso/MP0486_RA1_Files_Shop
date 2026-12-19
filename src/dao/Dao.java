package dao;

import java.util.ArrayList;

import model.Employee;
import model.Product;

public interface Dao {
	
	public void connect();

	public void disconnect();

	public Employee getEmployee(int employeeId, String password);
	public boolean insertEmployee(Employee employee);
	public boolean writeInventory(ArrayList<Product> inventory);
	public ArrayList<Product> getInventory();
	public void deleteProduct(int productId);
	public void addProduct(Product product);
	public void updateProduct(Product product);
}
