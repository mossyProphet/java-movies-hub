package ru.practicum.moviehub.model;

public class Movie {
    private int id;
    private String title;
    private int year;
    // геттеры, сеттеры, конструкторы
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public Movie(int id, String title, int year){
        this.setId(id);
        this.setTitle(title);
        this.setYear(year);
    }
}