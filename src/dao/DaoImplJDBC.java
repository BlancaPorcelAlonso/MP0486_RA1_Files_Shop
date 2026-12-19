package dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;

import model.Amount;
import model.Employee;
import model.Product;

public class DaoImplJDBC implements Dao {

    Connection connection;

    @Override
    public void connect() {
        String baseUrl = "jdbc:mysql://localhost:3306";
        String user = "root";
        String pass = "";

        try {
            // 1) crear la base de datos si no existe
            try (Connection setup = DriverManager.getConnection(baseUrl, user, pass); Statement stmt = setup.createStatement()) {
                stmt.executeUpdate("CREATE DATABASE IF NOT EXISTS shop");
            }

            // 2) conectar a ella y crear las tablas
            connection = DriverManager.getConnection(baseUrl + "/shop", user, pass);
            try (Statement stmt = connection.createStatement()) {
                stmt.executeUpdate("CREATE TABLE IF NOT EXISTS employee (" + "employeeId INT PRIMARY KEY, "
                        + "name VARCHAR(100), " + "password VARCHAR(100))");

                stmt.executeUpdate("CREATE TABLE IF NOT EXISTS inventory (" + "id INT AUTO_INCREMENT PRIMARY KEY, "
                        + "name VARCHAR(100), " + "wholesalerPrice DOUBLE, "
                        + "available BOOLEAN, " + "stock INT)");

                stmt.executeUpdate("CREATE TABLE IF NOT EXISTS historical_inventory (" + "id INT AUTO_INCREMENT PRIMARY KEY, "
                        + "id_product INT, " + "name VARCHAR(100), "
                        + "wholesalerPrice DOUBLE, " + "available BOOLEAN, "
                        + "stock INT, " + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
            }
        } catch (SQLException e) {
            // que el error real salga a la luz en vez de un NPE más adelante
            throw new RuntimeException("No se pudo conectar a la base de datos", e);
        }
    }

    @Override
    public void disconnect() {
        // TODO Auto-generated method stub
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
        }

    }

    @Override
    @SuppressWarnings("CallToPrintStackTrace")
    public Employee getEmployee(int employeeId, String password) {
        Employee employee = null;
        String query = "select * from employee where employeeId= ? and password = ? ";

        try (PreparedStatement ps = connection.prepareStatement(query)) {
            ps.setInt(1, employeeId);
            ps.setString(2, password);
            // System.out.println(ps.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    employee = new Employee(rs.getInt(1), rs.getString(2), rs.getString(3));
                }
            }
        } catch (SQLException e) {
            // in case error in SQL
            e.printStackTrace();
        }
        return employee;
    }

    @Override
    @SuppressWarnings("CallToPrintStackTrace")
    public boolean insertEmployee(Employee employee) {
        boolean success = false;
        String query = "insert into employee (employeeId, name, password) values (?, ?, ?)";

        try (PreparedStatement ps = connection.prepareStatement(query)) {
            ps.setInt(1, employee.getEmployeeId());
            ps.setString(2, employee.getName());
            ps.setString(3, employee.getPassword());

            int rows = ps.executeUpdate();
            success = rows > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return success;
    }

    // 2.a. getInventory
    @Override
    @SuppressWarnings("CallToPrintStackTrace")
    public ArrayList<Product> getInventory() {
        @SuppressWarnings("Convert2Diamond")
        ArrayList<Product> inventory = new ArrayList<Product>();

        String sql = "SELECT id, name, wholesalerPrice, available, stock FROM inventory";

        try (PreparedStatement ps = connection.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                int id = rs.getInt("id");
                String name = rs.getString("name");
                double wholesalerPrice = rs.getDouble("wholesalerPrice");
                boolean available = rs.getBoolean("available");
                int stock = rs.getInt("stock");

                // add product to inventory
                Product product = new Product(name, new Amount(wholesalerPrice), available, stock);
                product.setId(id);
                inventory.add(product);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return inventory;
    }

    // 2.b. writeInventory
    @Override
    @SuppressWarnings("CallToPrintStackTrace")
    public boolean writeInventory(ArrayList<Product> inventory) {
        String insertSql = "INSERT INTO historical_inventory "
                + "(id_product, name, wholesalerPrice, available, stock) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (PreparedStatement psInsert = connection.prepareStatement(insertSql)) {

            // todo o nada: si algo falla, se deshace todo
            connection.setAutoCommit(false);

            for (Product product : inventory) {
                double price = product.getWholesalerPrice().getValue();

                // insertar producto en el historico
                psInsert.setInt(1, product.getId());
                psInsert.setString(2, product.getName());
                psInsert.setDouble(3, price);
                psInsert.setBoolean(4, product.isAvailable());
                psInsert.setInt(5, product.getStock());
                psInsert.executeUpdate();
            }

            connection.commit();
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            try {
                connection.rollback();
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            return false;

        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // 2.c. addProduct
    @Override
    @SuppressWarnings("CallToPrintStackTrace")
    public void addProduct(Product product) {
        String sql = "INSERT INTO inventory (name, wholesalerPrice, available, stock) VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, product.getName());
            ps.setDouble(2, product.getWholesalerPrice().getValue());
            ps.setBoolean(3, product.isAvailable());
            ps.setInt(4, product.getStock());
            ps.executeUpdate();

            // recuperar el id generado en la base de datos
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    product.setId(rs.getInt(1));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // 2.d. updateProduct
    @Override
    @SuppressWarnings("CallToPrintStackTrace")
    public void updateProduct(Product product) {
        String sql = "UPDATE inventory SET name = ?, wholesalerPrice = ?, available = ?, stock = ? WHERE id = ?";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, product.getName());
            ps.setDouble(2, product.getWholesalerPrice().getValue());
            ps.setBoolean(3, product.isAvailable());
            ps.setInt(4, product.getStock());
            ps.setInt(5, product.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // 2.e. deleteProduct
    @Override
    @SuppressWarnings("CallToPrintStackTrace")
    public void deleteProduct(int productId) {
        String sql = "DELETE FROM inventory WHERE id = ?";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, productId);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}